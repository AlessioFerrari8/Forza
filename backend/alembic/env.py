"""Alembic setup: the address comes from the app settings, the tables from the models"""

from app.config import Settings
from app.db import Base, make_engine
from alembic import context


def run() -> None:
    engine = make_engine(Settings().database_url)
    with engine.connect() as connection:
        # batch: SQLite can't change a column, so Alembic rebuilds the table
        context.configure(connection = connection, target_metadata = Base.metadata, render_as_batch = True)
        with context.begin_transaction():
            context.run_migrations()
    engine.dispose()
    
    
run()