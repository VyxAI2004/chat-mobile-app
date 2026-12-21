from __future__ import annotations

import re
from typing import Annotated

from pydantic import BaseModel, BeforeValidator, ConfigDict, Field

from .user import UserResponse

_PHONE_SEPARATORS = re.compile(r"[\s.\-]+")


def _normalize_phone(value: object) -> object:
    if isinstance(value, str):
        return _PHONE_SEPARATORS.sub("", value.strip())
    return value


PhoneNumber = Annotated[
    str,
    BeforeValidator(_normalize_phone),
    Field(pattern=r"^\+?[0-9]{8,15}$"),
]


class RegisterRequest(BaseModel):
    phone: PhoneNumber
    password: str = Field(min_length=8, max_length=128)
    display_name: str = Field(min_length=1, max_length=100)

    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)


class LoginRequest(BaseModel):
    phone: PhoneNumber
    password: str = Field(min_length=1, max_length=128)

    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)


class AuthResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"
    user: UserResponse

    model_config = ConfigDict(from_attributes=True)
