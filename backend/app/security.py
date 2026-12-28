"""Password hashes (argon2id), signed access tokens (JWT) and random refresh tokens"""

import hashlib
import secrets
import time

import jwt
from argon2 import PasswordHasher
from argon2.exceptions import Argon2Error, InvalidHashError

from app.config import Settings

ALGORITHM = "HS256"
ISSUER = "Forza"

class PasswordService:
    def __init__(self, settings: Settings) -> None:
        self._hasher = PasswordHasher(time_cost = settings.argon2_time_cost,
                                      memory_cost = settings.argon2_memory_kib,
                                      parallelism = settings.argon2_parallelism)
        # checked when the email doesn't exist, so the answer takes the same time
        self._dummy = self._hasher.hash(secrets.token_urlsafe(16))

    def hash(self, password: str) -> str:
        return self._hasher.hash(password)

    def verify(self, stored_hash: str | None, password: str) -> bool:
        try:
            self._hasher.verify(stored_hash or self._dummy, password)
        except (Argon2Error, InvalidHashError):
            return False
        return stored_hash is not None

    def needs_rehash(self, stored_hash: str) -> bool:
        """True if the cost in the settings changed after this hand was made"""
        return self._hasher.check_needs_rehash(stored_hash)


class TokenService:
    def __init__(self, settings: Settings) -> None:
        self._secret = settings.jwt_secret.get_secret_value()
        self.access_ttl_s = settings.access_token_ttl_s
        self.refresh_ttl_ms = settings.refresh_token_ttl_days * 24 * 3600 * 1000

    def create_access(self, user_id: str) -> str:
        now = int(time.time())
        claims = {"sub": user_id, "iss": ISSUER, "iat": now, "exp": now + self.access_ttl_s}
        return jwt.encode(claims, self._secret, algorithm = ALGORITHM)

    def read_access(self, token: str) -> str | None:
        """The user id, or None if the token is expired, changed or signed by someone else"""
        try:
            # the algorithm is fixed here: the one written in the token can't be trusted
            claims = jwt.decode(token, self._secret, algorithms = [ALGORITHM], issuer = ISSUER,
                                options = {"require": ["exp", "sub", "iss"]})

        except jwt.PyJWTError:
            return None

        return claims["sub"]



def new_refresh_token() -> str:
    return secrets.token_urlsafe(32)

def hash_token(token: str) -> str:
    # the token is random and long: a fast hash is enough, unlike for passwords
    return hashlib.sha256(token.encode()).hexdigest()
