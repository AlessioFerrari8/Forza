"""Creates and closes the sessions of a user (one family of refresh tokens per login)"""

import uuid

from pytest import Session

from app.models import RefreshToken, User
from app.schemas.auth import TokenPair, UserOut
from app.security import TokenService, hash_token, new_refresh_token
from app.db import now_ms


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
    
    