"""Db tables. Times are all UTC ms"""

from typing import Any

from sqlalchemy import JSON, BigInteger, Boolean, ForeignKey, String, UniqueConstraint
from sqlalchemy.orm import Mapped, mapped_column

from app.db import Base


class FoodCache(Base):
    """OFF answers already normalized, 'not found' included"""

    __tablename__ = "food_cache"

    key: Mapped[str] = mapped_column(String(160), primary_key = True)
    found: Mapped[bool] = mapped_column(Boolean)
    payload: Mapped[dict[str, Any] | None] = mapped_column(JSON, nullable = True)
    fetched_at: Mapped[int] = mapped_column(BigInteger, index = True)

class User(Base):
    __tablename__ = "users"

    id: Mapped[str] = mapped_column(String(36), primary_key = True)
    email: Mapped[str] = mapped_column(String(254), unique = True, index = True)
    password_hash: Mapped[str] = mapped_column(String(255))
    created_at: Mapped[int] = mapped_column(BigInteger)
    # number of the last change saved for this user: every change takes the next one
    sync_seq: Mapped[int] = mapped_column(BigInteger, default = 0, server_default = "0")

class RefreshToken(Base):
    """One row per refresh token. A login starts a family, so every refresh adds a member"""

    __tablename__ = "refresh_tokens"

    id: Mapped[str] = mapped_column(String(36), primary_key = True)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete = "CASCADE"), index = True)
    # SHA-256 of the token: who reads the db can't use it to sign in
    token_hash: Mapped[str] = mapped_column(String(64), unique = True)
    family_id: Mapped[str] = mapped_column(String(36), index = True)
    created_at: Mapped[int] = mapped_column(BigInteger)
    expires_at: Mapped[int] = mapped_column(BigInteger)
    revoked_at: Mapped[int | None] = mapped_column(BigInteger, nullable = True)

class SyncRecord(Base):
    # One record of the app, from any of its tables. The server never looks inside `data`

    __tablename__ = "sync_records"
    __table_args__ = (
        # also the index used to read 'everything after change number N'
        UniqueConstraint("user_id", "server_seq", name = "uq_sync_records_user_seq"),
    )

    user_id: Mapped[str] = mapped_column(ForeignKey("users.id", ondelete = "CASCADE"), primary_key = True)
    table_name: Mapped[str] = mapped_column(String(32), primary_key = True)
    record_id: Mapped[str] = mapped_column(String(36), primary_key = True)
    data: Mapped[dict[str, Any]] = mapped_column(JSON)
    updated_at: Mapped[int] = mapped_column(BigInteger)
    deleted_at: Mapped[int | None] = mapped_column(BigInteger, nullable = True)
    server_seq: Mapped[int] = mapped_column(BigInteger)
