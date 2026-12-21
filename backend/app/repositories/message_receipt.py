from __future__ import annotations

from datetime import datetime
from uuid import UUID

from pydantic import BaseModel
from sqlalchemy import and_, func, or_, select, update
from sqlalchemy.orm import Session

from app.models.message import Message
from app.models.message_receipt import MessageReceipt

from .base import BaseRepository


class MessageReceiptRepository(
    BaseRepository[MessageReceipt, BaseModel, BaseModel]
):
    def __init__(self, db: Session) -> None:
        super().__init__(MessageReceipt, db)

    def get_receipt(
        self, message_id: UUID, user_id: UUID
    ) -> MessageReceipt | None:
        return self.db.get(MessageReceipt, (message_id, user_id))

    def list_read_message_ids_for_other_users(
        self, message_ids: list[UUID], user_id: UUID
    ) -> set[UUID]:
        if not message_ids:
            return set()
        statement = select(MessageReceipt.message_id).where(
            MessageReceipt.message_id.in_(message_ids),
            MessageReceipt.user_id != user_id,
            MessageReceipt.read_at.is_not(None),
        )
        return set(self.db.execute(statement).scalars().all())

    def mark_delivered(
        self, message_id: UUID, user_id: UUID, delivered_at: datetime
    ) -> MessageReceipt:
        receipt = self.get_receipt(message_id, user_id)
        if receipt is None:
            return self.create(
                {
                    "message_id": message_id,
                    "user_id": user_id,
                    "delivered_at": delivered_at,
                    "read_at": None,
                }
            )
        if receipt.delivered_at is None:
            receipt.delivered_at = delivered_at
            self.db.flush()
            self.db.refresh(receipt)
        return receipt

    def mark_read(
        self, message_id: UUID, user_id: UUID, read_at: datetime
    ) -> MessageReceipt:
        receipt = self.get_receipt(message_id, user_id)
        if receipt is None:
            return self.create(
                {
                    "message_id": message_id,
                    "user_id": user_id,
                    "delivered_at": read_at,
                    "read_at": read_at,
                }
            )
        if receipt.read_at is None:
            receipt.read_at = read_at
        if receipt.delivered_at is None:
            receipt.delivered_at = read_at
        self.db.flush()
        self.db.refresh(receipt)
        return receipt

    def mark_read_through(
        self,
        *,
        conversation_id: UUID,
        user_id: UUID,
        server_time_ms: int,
        message_id: UUID,
        read_at: datetime,
    ) -> None:
        message_ids = (
            select(Message.id)
            .where(
                Message.conversation_id == conversation_id,
                Message.sender_id != user_id,
                or_(
                    Message.server_time_ms < server_time_ms,
                    and_(
                        Message.server_time_ms == server_time_ms,
                        Message.id <= message_id,
                    ),
                ),
            )
        )
        statement = (
            update(MessageReceipt)
            .where(
                MessageReceipt.user_id == user_id,
                MessageReceipt.message_id.in_(message_ids),
                MessageReceipt.read_at.is_(None),
            )
            .values(
                read_at=read_at,
                delivered_at=func.coalesce(
                    MessageReceipt.delivered_at, read_at
                ),
            )
        )
        self.db.execute(statement)
        self.db.flush()
