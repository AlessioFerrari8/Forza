from __future__ import annotations

from typing import Literal

from fastapi import APIRouter, Response, status
from pydantic import BaseModel
from sqlalchemy import text

from app.config import APP_VERSION
from app.db import DB

router = APIRouter(tags=["health"])


class HealthOut(BaseModel):
    status: Literal["ok", "degraded"]
    db: Literal["ok", "error"]
    version: str


@router.get(
    "/health",
    response_model=HealthOut,
    responses={503: {"model": HealthOut, "description": "Database not reachable"}},
)
def health(db: DB, response: Response) -> HealthOut:
    try:
        db.execute(text("SELECT 1"))
        ok = True
    except Exception:  # noqa: BLE001 - the probe must never fail
        ok = False
        response.status_code = status.HTTP_503_SERVICE_UNAVAILABLE
    return HealthOut(
        status="ok" if ok else "degraded",
        db="ok" if ok else "error",
        version=APP_VERSION,
    )
