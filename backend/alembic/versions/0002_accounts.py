"""
accounts

Revision ID: 0002
Revises 0001
"""

import sqlalchemy as sa
from alembic import op

revision = "0002"
down_revision = "0001"
branch_labels = None
depends_on = None

def upgrade() -> None:
    op.create_table(
        "users",
        sa.Column("id", sa.String(36), primary_key = True),
        sa.Column("email", sa.String(254), nullable = False),
        sa.Column("password_hash", sa.String(255), nullable = False),
        sa.Column("created_at", sa.BigInteger, nullable = False),
    )
    op.create_index("ix_users_email", "users", ["email"], unique = True)
    op.create_table(
        "refresh_tokens",
        sa.Column("id", sa.String(36), primary_key = True),
        sa.Column("user_id", sa.String(36), sa.ForeignKey("users.id", ondelete = "CASCADE"),
                  nullable = False),
        sa.Column("token_hash", sa.String(64), nullable = False, unique = True),
        sa.Column("family_id", sa.String(36), nullable = False),
        sa.Column("created_at", sa.BigInteger(), nullable = False),
        sa.Column("expires_at", sa.BigInteger(), nullable = False),
        sa.Column("revoked_at", sa.BigInteger(), nullable = True),
    )
    op.create_index("ix_refresh_tokens_user_id", "refresh_tokens", ["user_id"])
    op.create_index("ix_refresh_tokens_family_id", "refresh_tokens", ["family_id"])

def downgrade() -> None:
    op.drop_table("refresh_tokens")
    op.drop_table("users")
