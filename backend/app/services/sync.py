"""Sync: the phone sends what changed, the newest version of each record wins (last write wins)"""

from __future__ import annotations

from typing import Any
from uuid import UUID

from pydantic import ValidationError
from sqlalchemy import select, update
from sqlalchemy.orm import Session

from app.db import now_ms
from app.models import SyncRecord, User
from app.schemas.sync import TABLES, Conflict, SyncRequest, SyncResponse

# How far ahead the clock of a phone can be. With no limit, a phone set to 2030 would win forever
MAX_SKEW_MS = 5 * 60_000

_META = {"id", "updated_at", "deleted_at"}

def to_dict(row: SyncRecord) -> dict[str, Any]:
    return {"id": row.record_id, "updated_at": row.updated_at, "deleted_at": row.deleted_at, **row.data}

def _next_seq(db: Session, user_id: str) -> int:
    return db.execute(update(User).where(User.id == user_id).values(sync_seq = User.sync_seq + 1)
                      .returning(User.sync_seq)).scalar_one()

def _readable_id(raw: dict[str, Any]) -> str:
    # The id of a broken, if there is none: it goes back to the phone in the conflict
    try:
        return str(UUID(raw.get("id")))
    except (ValueError, TypeError, AttributeError):
        return ""

def _save(db: Session, user: User, table: str, raw: dict[str, Any], now: int) -> int | Conflict | None:
    # the number given to the change, or the conflict, or None if there was nothing to do
    try:
        rec = TABLES[table].model_validate(raw)
    except ValidationError:
        return Conflict(table = table, id = _readable_id(raw), reason = "invalid")
    rid = str(rec.id)
    if table == "profile" and rid != user.id:
        return Conflict(table = table, id = rid, reason = "invalid")
    if max(rec.updated_at, rec.deleted_at or 0) > now + MAX_SKEW_MS:
        return Conflict(table = table, id = rid, reason = "clock_skew")

    data = rec.model_dump(mode = "json", exclude = _META)
    row = db.get(SyncRecord, (user.id, table, rid))
    if row is None:
        row = SyncRecord(user_id = user.id, table_name = table, record_id = rid)
        db.add(row)
    elif (row.updated_at, row.deleted_at, row.data) == (rec.updated_at, rec.deleted_at, data):
        # the phone never got our answer and is sending it again
        return None
    elif rec.updated_at <= row.updated_at:
        return Conflict(table = table, id = rid, reason = "stale", server_record = to_dict(row))
    row.data = data
    row.updated_at = rec.updated_at
    row.deleted_at = rec.deleted_at
    row.server_seq = _next_seq(db, user.id)
    db.flush()
    return row.server_seq

def _changes_after(db: Session, user: User, cursor: int, limit: int) -> tuple[list[SyncRecord], bool]:
    # the next page of changes, oldest first, and whether there are others after it

    # one more than the page: if it is there, another page exists
    rows = list(db.scalars(select(SyncRecord)
                           .where(SyncRecord.user_id == user.id, SyncRecord.server_seq > cursor)
                           .order_by(SyncRecord.server_seq).limit(limit + 1)))
    return rows[:limit], len(rows) > limit

def run_sync(db: Session, user: User, req: SyncRequest, page_size: int) -> SyncResponse:
    now = now_ms()
    # A write first, even if it changes nothing: SQLite locks the db here, so two phones syncing together go
    # together go one after the other instead of failing halfway
    last_seq = db.execute(update(User).where(User.id == user.id).values(sync_seq = User.sync_seq)
                          .returning(User.sync_seq)).scalar_one()
    # a number we never gave: the db was restored from an old backup. Start again from 0
    cursor = req.cursor if req.cursor <= last_seq else 0
    db.execute(update(User).where(User.id == user.id).values(sync_seq = User.sync_seq))

    results = [_save(db, user, table, raw, now) for table in TABLES for raw in req.changes.get(table, [])]
    conflicts = [r for r in results if isinstance(r, Conflict)]
    just_saved = {r for r in results if isinstance(r, int)}

    rows, has_more = _changes_after(db, user, cursor, page_size)
    changes: dict[str, list[dict[str, Any]]] = {}
    for row in rows:
        # what this phone has just sent doesn't go back to it
        if row.server_seq not in just_saved:
            changes.setdefault(row.table_name, []).append(to_dict(row))
    db.commit()
    return SyncResponse(cursor = rows[-1].server_seq if rows else cursor, has_more = has_more,
                        server_time = now_ms(), changes = changes, conflicts = conflicts)
