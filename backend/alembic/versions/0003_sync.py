"""
Sync

Revision ID: 0003
Revises 0002
"""

import sqlalchemy as sa
from alembic import op

revision = "0003"
down_revision = "0002"
branch_labels = None
depends_on = None

def upgrade() -> None:
    op.add_column("users", sa.Column("sync_seq", sa.BigInteger(), server_default = "0", nullable = False))
    op.create_table(
        "sync_records",
        sa.Column("user_id", sa.String(36), sa.ForeignKey("users.id", ondelete = "CASCADE"),
                  primary_key = True),
        sa.Column("table_name", sa.String(32), primary_key = True),
        sa.Column("record_id", sa.String(36), primary_key = True),
        sa.Column("data", sa.JSON(), nullable = False),
        sa.Column("updated_at", sa.BigInteger(), nullable = False),
        sa.Column("deleted_at", sa.BigInteger(), nullable = True),
        sa.Column("server_seq", sa.BigInteger(), nullable = False),
        sa.UniqueConstraint("user_id", "server_seq", name = "uq_sync_records_user_seq"),
    )

def downgrade() -> None:
    op.drop_table("sync_records")
    op.drop_column("users", "sync_seq")

