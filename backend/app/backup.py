""" Copies the db while the server is running, and keeps the last ones """

import sqlite3
import sys
from contextlib import closing
from datetime import UTC, datetime
from pathlib import Path

from sqlalchemy import make_url

from app.config import Settings

KEEP = 14

def backup(source: Path, folder: Path, now: datetime) -> Path:
    if not source.is_file():
        raise FileNotFoundError(source) # connect() would create an empty db
    folder.mkdir(mode = 0o700, parents = True, exist_ok = True)
    target = folder / f"forza-{now:%Y%m%d-%H%M%S}.db"
    partial = target.with_suffix(".partial")
    # not a plain copy of the file: the latest changes can still be in the -wal file next to it
    with closing(sqlite3.connect(source)) as src, closing(sqlite3.connect(partial)) as dst:
        src.backup(dst)
        [(result,)] = dst.execute("PRAGMA integrity_check").fetchall()
        if result != "ok":
            raise RuntimeError(f"broken backup: {result}")
    partial.chmod(0o600)
    # the final name only at the end: an interrupted copy never looks like a good one
    partial.rename(target)
    for old in sorted(folder.glob("forza-*.db"))[:-KEEP]:
        old.unlink()
    return target

def main() -> int:
    if len(sys.argv) != 2:
        print("usage: python -m app.backup <folder>", file = sys.stderr)
        return 2
    source = make_url(Settings().database_url).database
    print(backup(Path(source or ""), Path(sys.argv[1]), datetime.now(UTC)))
    return 0

if __name__ == "__main__":
    sys.exit(main())
