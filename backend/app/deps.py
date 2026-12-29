"""Who is catching: reads the access token and loads the user"""

from __future__ import annotations
 
from typing import Annotated
 
from fastapi import Depends, HTTPException, Request, status
from fastapi.security import HTTPAuthorizationCredentials, HTTPBearer
 
from app.db import DB
from app.models import User

_bearer = HTTPBearer(auto_error = False)

def current_user(request: Request, db: DB, 
                     cred: Annotated[HTTPAuthorizationCredentials | None, Depends(_bearer)]) -> User:
    
    user_id = request.app.state.tokens.read_access(cred.credentials) if cred else None
    # a valid token can outlive its account by some minutes: the user must still be there
    user = db.get(User, user_id) if user_id else None
    if user is None:
        raise HTTPException(status.HTTP_401_UNAUTHORIZED, detail = "Non autenticato", 
                            headers = {"WWW-Authenticate": "Bearer"})
    
    return user

CurrentUser = Annotated[User, Depends(current_user)]