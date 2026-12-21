from __future__ import annotations

from uuid import UUID

from sqlalchemy import and_, desc, func, or_, select
from sqlalchemy.orm import Session

from app.models.message import Message
from app.models.message_receipt import MessageReceipt
from app.schemas.dto.message import CreateMessageRequest

from .base import BaseRepository


class MessageRepository(
    BaseRepository[Message, CreateMessageRequest, CreateMessageRequest]
):
    def __init__(self, db: Session) -> None:
        super().__init__(Message, db)

    def get_by_client_id(self, client_id: str) -> Message | None:
        stmt = self._get_query().where(Message.client_id == client_id)
        return self.db.execute(stmt).scalars().first()

    def get_by_media_url(self, media_url: str) -> Message | None:
        stmt = self._get_query().where(Message.media_url == media_url)
        return self.db.execute(stmt).scalars().first()

    def list_before(
        self,
        conversation_id: UUID,
        *,
        before_ms: int | None = None,
        before_id: UUID | None = None,
        limit: int = 50,
    ) -> list[Message]:
        stmt = self._get_query().where(
            Message.conversation_id == conversation_id
        )
        if before_ms is not None:
            if before_id is None:
                stmt = stmt.where(Message.server_time_ms < before_ms)
            else:
                stmt = stmt.where(
                    or_(
                        Message.server_time_ms < before_ms,
                        and_(
                            Message.server_time_ms == before_ms,
                            Message.id < before_id,
                        ),
                    )
                )
        stmt = (
            stmt.order_by(desc(Message.server_time_ms), desc(Message.id))
            .limit(limit)
        )
        return list(self.db.execute(stmt).scalars().all())

    def get_latest(self, conversation_id: UUID) -> Message | None:
        messages = self.list_before(conversation_id, limit=1)
        return messages[0] if messages else None

    def count_unread(self, conversation_id: UUID, user_id: UUID) -> int:
        read_receipt = (
            select(MessageReceipt.message_id)
            .where(
                MessageReceipt.message_id == Message.id,
                MessageReceipt.user_id == user_id,
                MessageReceipt.read_at.is_not(None),
            )
            .exists()
        )
        stmt = (
            select(func.count(Message.id))
            .select_from(Message)
            .where(
                Message.conversation_id == conversation_id,
                Message.sender_id != user_id,
                Message.is_deleted.is_(False),
                ~read_receipt,
            )
        )
        return self.db.execute(stmt).scalar_one()
