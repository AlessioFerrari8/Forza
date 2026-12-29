"""Creates and closes the sessions of a user (one family of refresh tokens per login)"""

import uuid

from pytest import Session
from sqlalchemy import delete, select, update

from app.models import RefreshToken, User
from app.schemas.auth import TokenPair, UserOut
from app.security import TokenService, hash_token, new_refresh_token
from app.db import now_ms

# A phone that loses the signal never sees the answer to its refresh, and tries again with the old token
RETRY_WINDOW_MS = 60_000

def user_out(user: User) -> UserOut:
    return UserOut(id = user.id, email = user.email, created_at = user.created_at)

def open_session(db: Session, tokens: TokenService, user: User, family_id: str | None = None) -> TokenPair:
    # new token pair. Without `family_id` it is a new login. The caller commits
    refresh = new_refresh_token()
    now = now_ms()
    db.add(RefreshToken(id = str(uuid.uuid4()), user_id = user.id, token_hash = hash_token(refresh),
                        family_id = family_id or str(uuid.uuid4()), created_at = now,
                        expires_at = now + tokens.refresh_ttl_ms))
    return TokenPair(access_token = tokens.create_access(user.id), refresh_token = refresh,
                     expires_in = tokens.access_ttl_s, user = user_out(user))
    
    
def find_token(db: Session, refresh: str) -> RefreshToken | None:
    return db.scalar(select(RefreshToken).where(RefreshToken.token_hash == hash_token(refresh)))

def close_family(db: Session, family_id: str) -> None:
    db.execute(update(RefreshToken)
               .where(RefreshToken.family_id == family_id, RefreshToken.revoked_at.is_(None))
               .values(revoked_at = now_ms()))
    
def renew_session(db: Session, tokens: TokenService, refresh: str) -> TokenPair | None:
    # trades a refresh token for a new pair. None if it is not valid.
    row = find_token(db, refresh)
    now = now_ms()
    if row is None or row.expires_at <= now:
        return None
    if row.revoked_at is not None:
        family_open = db.scalar(select(RefreshToken.id).where(
            RefreshToken.family_id == row.family_id, RefreshToken.revoked_at.is_(None)).limit(1))
        if not family_open or now - row.revoked_at > RETRY_WINDOW_MS:
            # an old token used again: someone copied it. Close the whole session, thief included
            close_family(db, row.family_id)
            db.commit()
            return None
    row.revoked_at = row.revoked_at or now
    pair = open_session(db, tokens, db.get(User, row.user_id), row.family_id)
    db.commit()
    return pair

def set_password(db: Session, user: User, password_hash: str) -> None:
    # changes the password and signs out every phone. The caller commits
    user.password_hash = password_hash
    db.execute(delete(RefreshToken).where(RefreshToken.user_id == user.id))