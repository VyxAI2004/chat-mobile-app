from __future__ import annotations

from fastapi import HTTPException, status
from sqlalchemy.exc import IntegrityError

from app.core.logger import service_boundary
from app.core.security import (
    create_access_token,
    get_password_hash,
    needs_rehash,
    verify_password,
)
from app.core.unit_of_work import UnitOfWork
from app.schemas.dto.auth import AuthResponse, LoginRequest, RegisterRequest
from app.schemas.dto.user import UserResponse


class AuthService:
    def __init__(self, uow: UnitOfWork) -> None:
        self.uow = uow

    @service_boundary("Register user")
    def register(self, payload: RegisterRequest) -> AuthResponse:
        with self.uow:
            if self.uow.users.get_by_phone(payload.phone) is not None:
                raise HTTPException(
                    status_code=status.HTTP_409_CONFLICT,
                    detail="Phone already registered",
                )
            try:
                with self.uow.db.begin_nested():
                    user = self.uow.users.create(
                        {
                            "phone": payload.phone,
                            "display_name": payload.display_name,
                            "password_hash": get_password_hash(
                                payload.password
                            ),
                        }
                    )
            except IntegrityError:
                if self.uow.users.get_by_phone(payload.phone) is None:
                    raise
                raise HTTPException(
                    status_code=status.HTTP_409_CONFLICT,
                    detail="Phone already registered",
                )
            return AuthResponse(
                access_token=create_access_token(user.id),
                user=UserResponse.model_validate(user),
            )

    @service_boundary("Login user")
    def login(self, payload: LoginRequest) -> AuthResponse:
        with self.uow:
            user = self.uow.users.get_by_phone(payload.phone)
            if user is None or not verify_password(
                payload.password, user.password_hash
            ):
                raise HTTPException(
                    status_code=status.HTTP_401_UNAUTHORIZED,
                    detail="Invalid phone or password",
                )
            if needs_rehash(user.password_hash):
                self.uow.users.update(
                    user,
                    {"password_hash": get_password_hash(payload.password)},
                )
            return AuthResponse(
                access_token=create_access_token(user.id),
                user=UserResponse.model_validate(user),
            )
