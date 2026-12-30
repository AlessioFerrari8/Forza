from __future__ import annotations

from fastapi import APIRouter, Request

from app.db import DB
from app.deps import CurrentUser
from app.schemas.sync import SyncRequest, SyncResponse
from app.services.sync import run_sync

router = APIRouter(tags = ["sync"], responses = {401: {"description": "Not signed in"}})

@router.post("/sync", response_model = SyncResponse)
def sync(body: SyncRequest, request: Request, user: CurrentUser, db: DB) -> SyncResponse:
    # Saves the changes of the phone and answers with the ones it has not seen yet
    # Sending the same request twice is safe: the second time changes nothing
    return run_sync(db, user, body, request.app.state.settings.sync_page_size)
