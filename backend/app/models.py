"""Db tables. Times are all UTC ms"""

from typing import Any

from sqlalchemy import JSON, BigInteger, Boolean, String
from sqlalchemy.orm import Mapped, mapped_column

from app.db import Base


class FoodCache(Base):
    """OFF answers already normalized, 'not found' included"""

    __tablename__ = "food_cache"

    key: Mapped[str] = mapped_column(String(160), primary_key = True)
    found: Mapped[bool] = mapped_column(Boolean)
    payload: Mapped[dict[str, Any] | None] = mapped_column(JSON, nullable = True)
    fetched_at: Mapped[int] = mapped_column(BigInteger, index = True)
