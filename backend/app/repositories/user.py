from __future__ import annotations

from uuid import UUID

from sqlalchemy import or_, select
from sqlalchemy.orm import Session

from app.models.user import User
from app.schemas.dto.auth import RegisterRequest
from app.schemas.dto.user import UserUpdateRequest

from .base import BaseRepository


class UserRepository(BaseRepository[User, RegisterRequest, UserUpdateRequest]):
    def __init__(self, db: Session) -> None:
        super().__init__(User, db)

    def get_by_phone(self, phone: str) -> User | None:
        stmt = self._get_query().where(User.phone == phone)
        return self.db.execute(stmt).scalars().first()

    def get_by_avatar_url(self, avatar_url: str) -> User | None:
        stmt = self._get_query().where(User.avatar_url == avatar_url)
        return self.db.execute(stmt).scalars().first()

    def lock_by_ids(self, user_ids: list[UUID]) -> None:
        statement = (
            select(User.id)
            .where(User.id.in_(user_ids))
            .order_by(User.id)
            .with_for_update()
        )
        self.db.execute(statement).all()

    def search_users(
        self,
        *,
        exclude_user_id: UUID,
        phone: str | None = None,
        q: str | None = None,
        limit: int = 20,
    ) -> list[User]:
        stmt = self._get_query().where(User.id != exclude_user_id)
        if phone:
            stmt = stmt.where(User.phone.startswith(phone))
        if q:
            stmt = stmt.where(
                or_(
                    User.display_name.ilike(f"%{q}%"),
                    User.phone.startswith(q),
                )
            )
        stmt = stmt.order_by(User.display_name.asc()).limit(limit)
        return list(self.db.execute(stmt).scalars().all())
