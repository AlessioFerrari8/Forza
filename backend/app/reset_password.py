"""
For who forgot the password. There is no 'reset by email': the server doesn't send any

That's how it works:
On the server, from backend/:  .venv/bin/python -m app.reset_password someone@example.com
"""

import secrets
import sys

from sqlalchemy import select
from sqlalchemy.orm import Session

from app.config import Settings
from app.db import make_engine, make_session_factory
from app.models import User
from app.security import PasswordService
from app.services.sessions import set_password


def reset(db: Session, passwords: PasswordService, email: str) -> str | None:
    # sets a random password and returns it. None if nobody has this email
    user = db.scalar(select(User).where(User.email == email.strip().lower()))
    if user is None:
        return None
    password = secrets.token_urlsafe(9)
    set_password(db, user, passwords.hash(password))
    db.commit()
    return password

def main() -> int:
    if len(sys.argv) != 2:
        print("usage: python -m app.reset_password <email>", file = sys.stderr)
        return 2
    settings = Settings()
    with make_session_factory(make_engine(settings.database_url))() as db:
        password = reset(db, PasswordService(settings), sys.argv[1])
    if password is None:
        print("no account with this email", file = sys.stderr)
        return 1
    print(f"temporary password: {password}")
    print("change it from the app: Settings > Change password")
    return 0

if __name__ == "__main__":
    sys.exit(main())
