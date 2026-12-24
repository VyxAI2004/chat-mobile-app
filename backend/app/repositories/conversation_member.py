from __future__ import annotations

from uuid import UUID

from pydantic import BaseModel
from sqlalchemy import CursorResult, delete, select
from sqlalchemy.orm import Session, joinedload
from typing import Any, cast

from app.models.conversation_member import ConversationMember

from .base import BaseRepository


class ConversationMemberRepository(
    BaseRepository[ConversationMember, BaseModel, BaseModel]
):
    def __init__(self, db: Session) -> None:
        super().__init__(ConversationMember, db)

    def get_membership(
        self, conversation_id: UUID, user_id: UUID
    ) -> ConversationMember | None:
        return self.db.get(ConversationMember, (conversation_id, user_id))

    def is_member(self, conversation_id: UUID, user_id: UUID) -> bool:
        return self.get_membership(conversation_id, user_id) is not None

    def list_by_conversation(self, conversation_id: UUID) -> list[ConversationMember]:
        stmt = (
            select(ConversationMember)
            .where(ConversationMember.conversation_id == conversation_id)
            .order_by(ConversationMember.joined_at.asc())
        )
        return list(self.db.execute(stmt).scalars().all())

    def list_with_users(self, conversation_id: UUID) -> list[ConversationMember]:
        stmt = (
            select(ConversationMember)
            .options(joinedload(ConversationMember.user))
            .where(ConversationMember.conversation_id == conversation_id)
            .order_by(ConversationMember.joined_at.asc())
        )
        return list(self.db.execute(stmt).scalars().all())

    def remove_member(self, conversation_id: UUID, user_id: UUID) -> bool:
        stmt = delete(ConversationMember).where(
            ConversationMember.conversation_id == conversation_id,
            ConversationMember.user_id == user_id,
        )
        result = cast(CursorResult[Any], self.db.execute(stmt))
        self.db.flush()
        return result.rowcount > 0
