from __future__ import annotations

from fastapi import APIRouter

from app.deps import CurrentUser
from app.schemas.auth import UserOut
from app.services.sessions import user_out


router = APIRouter(prefix = "/account", tags = ["account"], responses = { 401: {"description": "Not signed in"} })

@router.get("", response_model = UserOut)
def me(user: CurrentUser) -> UserOut:
    return user_out(user)