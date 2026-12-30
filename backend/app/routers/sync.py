from __future__ import annotations

from fastapi import APIRouter

from app.db import DB
from app.deps import CurrentUser
from app.schemas.sync import SyncRequest, SyncResponse
from app.services.sync import run_sync

router = APIRouter(tags = ["sync"], responses = {401: {"description": "Not signed in"}})

@router.post("/sync", response_model = SyncResponse)
def sync(body: SyncRequest, user: CurrentUser, db: DB) -> SyncResponse:
    # Sending the same request twice is safe: the second time changes nothing
    return run_sync(db, user, body)
