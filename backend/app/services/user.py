from __future__ import annotations

from uuid import UUID

from fastapi import HTTPException, status

from app.core.logger import service_boundary
from app.core.security import get_password_hash, verify_password
from app.core.unit_of_work import UnitOfWork
from app.models.user import User
from app.schemas.dto.auth import RegisterRequest
from app.schemas.dto.user import (
    ChangePasswordRequest,
    UserResponse,
    UserUpdateRequest,
)

from .base import BaseService


class UserService(BaseService[User, RegisterRequest, UserUpdateRequest]):
    def __init__(self, uow: UnitOfWork) -> None:
        super().__init__(uow.users, uow)

    @service_boundary("Get current user")
    def get_me(self, user_id: UUID) -> UserResponse:
        user = self.get(user_id)
        if user is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="User not found",
            )
        return UserResponse.model_validate(user)

    @service_boundary("Update current user")
    def update_me(
        self, user_id: UUID, payload: UserUpdateRequest
    ) -> UserResponse:
        updated = self.update(
            user_id, payload.model_dump(exclude_unset=True)
        )
        if updated is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="User not found",
            )
        return UserResponse.model_validate(updated)

    @service_boundary("Search users")
    def search_users(
        self,
        current_user_id: UUID,
        *,
        phone: str | None = None,
        q: str | None = None,
        limit: int = 20,
    ) -> list[UserResponse]:
        with self.uow:
            users = self.uow.users.search_users(
                exclude_user_id=current_user_id,
                phone=phone,
                q=q,
                limit=max(1, min(limit, 100)),
            )
            return [UserResponse.model_validate(user) for user in users]

    @service_boundary("Check avatar url ownership")
    def has_avatar_url(self, avatar_url: str) -> bool:
        with self.uow:
            return self.uow.users.get_by_avatar_url(avatar_url) is not None

    @service_boundary("Change current user password")
    def change_password(
        self, user_id: UUID, payload: ChangePasswordRequest
    ) -> None:
        with self.uow:
            user = self.uow.users.get(user_id)
            if user is None:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail="User not found",
                )
            if not verify_password(payload.current_password, user.password_hash):
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="Current password is incorrect",
                )
            if payload.current_password == payload.new_password:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="New password must be different from current password",
                )
            self.uow.users.update(
                user,
                {"password_hash": get_password_hash(payload.new_password)},
            )
