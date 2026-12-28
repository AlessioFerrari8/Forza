""" 
food cache

Revision ID: 0001
"""
import sqlalchemy as sa
from alembic import op

revision = "0001"
down_revision = None
branch_labels = None
depends_on = None

def upgrade() -> None:
    op.create_table(
        "food_cache",
        sa.Column("key", sa.String(160), primary_key = True),
        sa.Column("found", sa.Boolean, nullable = False),
        sa.Column("payload", sa.JSON(), nullable = True),
        sa.Column("fetched_at", sa.BigInteger, nullable = False),        
    )
    op.create_index("ix_food_cache_fetched_at", "food_cache", ["fetched_at"])
    
def downgrade() -> None:
    op.drop_table("food_cache")