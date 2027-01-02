from __future__ import annotations

from fastapi import APIRouter, HTTPException, Request, status

from app.db import DB
from app.deps import CurrentUser
from app.schemas.sync import SyncRequest, SyncResponse
from app.services.sync import run_sync

router = APIRouter(tags = ["sync"], responses = {401: {"description": "Not signed in"}})

@router.post("/sync", response_model = SyncResponse, responses = {413: {"description": "Too many records"}})
def sync(body: SyncRequest, request: Request, user: CurrentUser, db: DB) -> SyncResponse:
    # Saves the changes of the phone and answers with the ones it has not seen yet
    # Sending the same request twice is safe: the second time changes nothing
    settings = request.app.state.settings
    if sum(len(records) for records in body.changes.values()) > settings.sync_max_push:
        raise HTTPException(status.HTTP_413_CONTENT_TOO_LARGE, detail = "Troppi record in una richiesta")
    return run_sync(db, user, body, settings.sync_page_size)
