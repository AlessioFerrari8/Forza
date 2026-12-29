from __future__ import annotations

from fastapi import APIRouter, Depends, HTTPException, Request, status

from app.db import DB
from app.deps import CurrentUser
from app.models import User
from app.ratelimit import auth_rate_limit
from app.schemas.auth import PasswordChange, PasswordConfirm, TokenPair, UserOut
from app.services.sessions import open_session, set_password, user_out

router = APIRouter(prefix = "/account", tags = ["account"],
                   responses = { 401: {"description": "Not signed in"} })

_WRONG_PASSWORD = {403: {"description": "Wrong password"}}

def _check_password(request: Request, user: User, password: str) -> None:
    # 403, not 401: with a 401 the app would think the token expired and ask for a new one
    if not request.app.state.passwords.verify(user.password_hash, password):
        raise HTTPException(status.HTTP_403_FORBIDDEN, detail = "Password errata")

@router.get("", response_model = UserOut)
def me(user: CurrentUser) -> UserOut:
    return user_out(user)

@router.post("/password", response_model = TokenPair, dependencies = [Depends(auth_rate_limit)],
             responses = _WRONG_PASSWORD)
def change_password(body: PasswordChange, request: Request, user: CurrentUser, db: DB) -> TokenPair:
    # every session is closed; the phone that asked goes on with the new pair
    _check_password(request, user, body.current_password)
    set_password(db, user, request.app.state.passwords.hash(body.new_password))
    pair = open_session(db, request.app.state.tokens, user)
    db.commit()
    return pair

@router.delete("", status_code = status.HTTP_204_NO_CONTENT, dependencies = [Depends(auth_rate_limit)],
               responses = _WRONG_PASSWORD)
def delete_account(body: PasswordConfirm, request: Request, user: CurrentUser, db: DB) -> None:
    # deletes the user for good. The foreign keys take everything else away (ON DELETE CASCADE)
    _check_password(request, user, body.password)
    db.delete(user)
    db.commit()
