from __future__ import annotations

from uuid import UUID

from fastapi import HTTPException, status

from app.core.logger import service_boundary
from app.core.unit_of_work import UnitOfWork
from app.models.user import User
from app.schemas.dto.user import UserResponse, UserUpdateRequest


class UserService:
    def __init__(self, uow: UnitOfWork) -> None:
        self.uow = uow

    @service_boundary("Get current user")
    def get_me(self, user_id: UUID) -> UserResponse:
        with self.uow:
            return UserResponse.model_validate(self._get_or_404(user_id))

    @service_boundary("Update current user")
    def update_me(
        self, user_id: UUID, payload: UserUpdateRequest
    ) -> UserResponse:
        with self.uow:
            user = self._get_or_404(user_id)
            updated = self.uow.users.update(
                user, payload.model_dump(exclude_unset=True)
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

    def _get_or_404(self, user_id: UUID) -> User:
        user = self.uow.users.get(user_id)
        if user is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="User not found",
            )
        return user
