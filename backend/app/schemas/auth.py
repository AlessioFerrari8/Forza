from __future__ import annotations

from typing import Annotated, Literal
 
from pydantic import AfterValidator, BaseModel, ConfigDict, EmailStr, Field



# "Ale@Example.com" and "ale@example.com" are the same account
Email = Annotated[EmailStr, Field(max_length = 254), AfterValidator(str.lower)]
NewPassword = Annotated[str, Field(min_length = 8, max_length = 256)]
# an existing password only has a maximum: a short one is simply wrong (401), not malformed (422)
AnyPassword = Annotated[str, Field(min_length = 1, max_length = 256)]

class _Strict(BaseModel):
    model_config = ConfigDict(extra = "forbid")
    
class RegisterRequest(_Strict):
    email: Email
    password: NewPassword
    
class LoginRequest(_Strict):
    email: Email
    password: AnyPassword
    
class RefreshRequest(_Strict):
    refresh_token: str = Field(min_length = 16, max_length = 256)
    
class PasswordConfirm(_Strict):
    password: AnyPassword
    
class PasswordChange(_Strict):
    current_password: AnyPassword
    new_password: NewPassword
    
class UserOut(BaseModel):
    id: str
    email: str
    created_at: int = Field(description = "UTC ms")
    
class TokenPair(BaseModel):
    access_token: str
    refresh_token: str
    token_type: Literal["bearer"] = "bearer"
    expires_in: int = Field(description = "Seconds the access token lasts")
    user: UserOut