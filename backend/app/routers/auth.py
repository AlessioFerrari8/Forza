from __future__ import annotations
 
import uuid
 
from fastapi import APIRouter, Depends, HTTPException, Request, status
from sqlalchemy import select
from sqlalchemy.exc import IntegrityError
 
from app.db import DB, now_ms
from app.models import User
from app.ratelimit import auth_rate_limit
from app.schemas.auth import LoginRequest, RegisterRequest, TokenPair
from app.services.sessions import open_session

router = APIRouter(prefix = "/auth", tags = ["auth"], dependencies = [Depends(auth_rate_limit)],
                   responses = { 429: {"description": "Too many requests"} })

@router.post("/register", response_model = TokenPair, status_code = status.HTTP_201_CREATED,
             response = { 409: {"description": "Email already used"} })
def register(body: RegisterRequest, request: Request, db: DB) -> TokenPair:
    state = request.app.state
    user = User(id = str(uuid.uuid4()), email = body.email, password_hash = state.passwords.hash(body.password),
                created_at = now_ms())
    db.add(user)
    try:
        # the unique index decides: checking first would let two requests at the same time through
        db.flush()
    except IntegrityError:
        db.rollback()
        raise HTTPException(status.HTTP_409_CONFLICT, detail = "Email già registrata") from None
    pair = open_session(db, state.tokens, user)
    db.commit()
    return pair

@router.post("/login", response_model = TokenPair, responses = { 401: {"description": "Wrong email or password"} })
def login(body: LoginRequest, request: Request, db: DB) -> TokenPair:
    state = request.app.state
    # per email too: changing IP doesn't give more guesses on the same account
    state.auth_limiter.check(f"login|{body.email}")
    user = db.scalar(select(User).where(User.email == body.email))
    # same answer and same time whether the email or password is wrong
    if not state.passwords.verify(user.password_hash if user else None, body.password) or user is None:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, detail = "Email o password non corretti")
    if state.passwords.needs_rehash(user.password_hash):
        user.password_hash = state.passwords.hash(body.password)
    pair = open_session(db, state.tokens, user)
    db.commit()
    return pair