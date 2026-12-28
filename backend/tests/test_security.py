import time

import jwt
import pytest
from pydantic import ValidationError

from app.security import ISSUER, PasswordService, TokenService, hash_token, new_refresh_token
from tests.conftest import make_settings


def test_password_hash():
    passwords = PasswordService(make_settings())
    stored = passwords.hash("correct horse")
    assert stored.startswith("$argon2id$")
    assert "correct horse" not in stored
    assert passwords.verify(stored, "correct horse")
    assert not passwords.verify(stored, "wrong horse")

def test_missing_user_never_matches():
    assert not PasswordService(make_settings()).verify(None, "anything")


def test_rehash_when_the_cost_grows():
    old = PasswordService(make_settings()).hash("correct horse")
    assert PasswordService(make_settings(argon2_time_cost=2)).needs_rehash(old)


def test_access_token():
    tokens = TokenService(make_settings())
    assert tokens.read_access(tokens.create_access("user-1")) == "user-1"
    assert tokens.read_access("not.a.token") is None


def test_token_from_another_server_is_refused():
    other = TokenService(make_settings(jwt_secret="another-secret-another-secret-1234567"))
    assert TokenService(make_settings()).read_access(other.create_access("user-1")) is None


def test_expired_token_is_refused():
    settings = make_settings()
    old = jwt.encode({"sub": "user-1", "iss": ISSUER, "exp": int(time.time()) - 5},
                     settings.jwt_secret.get_secret_value(), algorithm="HS256")
    assert TokenService(settings).read_access(old) is None


def test_refresh_tokens_are_unique_and_hashed():
    a, b = new_refresh_token(), new_refresh_token()
    assert a != b
    assert hash_token(a) != a
    assert len(hash_token(a)) == 64


def test_short_secret_stops_the_server():
    with pytest.raises(ValidationError):
        make_settings(jwt_secret="short")
