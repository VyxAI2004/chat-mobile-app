from __future__ import annotations

import time
from typing import TYPE_CHECKING
from uuid import UUID

from sqlalchemy import (
    BigInteger,
    Float,
    ForeignKey,
    Index,
    Integer,
    String,
    Text,
)
from sqlalchemy import Enum as SAEnum
from sqlalchemy.dialects.postgresql import UUID as PGUUID
from sqlalchemy.orm import Mapped, mapped_column, relationship

from app.shared.enums import MessageType

from .base import AIEntityMixin, Base

if TYPE_CHECKING:
    from .conversation import Conversation
    from .message_receipt import MessageReceipt
    from .user import User


def _epoch_ms_now() -> int:
    return int(time.time() * 1000)


class Message(AIEntityMixin, Base):

    __tablename__ = "messages"
    __table_args__ = (
        Index(
            "ix_messages_conversation_id_server_time_ms",
            "conversation_id",
            "server_time_ms",
        ),
    )

    client_id: Mapped[str] = mapped_column(
        String(36),
        unique=True,
        nullable=False,
        index=True,
    )
    conversation_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True),
        ForeignKey("conversations.id", ondelete="CASCADE"),
        nullable=False,
        index=True,
    )
    sender_id: Mapped[UUID] = mapped_column(
        PGUUID(as_uuid=True),
        ForeignKey("users.id", ondelete="RESTRICT"),
        nullable=False,
        index=True,
    )
    type: Mapped[MessageType] = mapped_column(
        SAEnum(MessageType, name="message_type"),
        nullable=False,
        default=MessageType.TEXT,
    )
    text: Mapped[str | None] = mapped_column(Text, nullable=True)
    media_url: Mapped[str | None] = mapped_column(String(500), nullable=True)
    file_name: Mapped[str | None] = mapped_column(String(255), nullable=True)
    mime_type: Mapped[str | None] = mapped_column(String(100), nullable=True)
    duration_ms: Mapped[int | None] = mapped_column(Integer, nullable=True)
    latitude: Mapped[float | None] = mapped_column(Float, nullable=True)
    longitude: Mapped[float | None] = mapped_column(Float, nullable=True)
    server_time_ms: Mapped[int] = mapped_column(
        BigInteger,
        nullable=False,
        index=True,
        default=_epoch_ms_now,
    )

    conversation: Mapped["Conversation"] = relationship(
        "Conversation",
        back_populates="messages",
    )
    sender: Mapped["User"] = relationship(
        "User",
        back_populates="sent_messages",
        foreign_keys=[sender_id],
    )
    receipts: Mapped[list["MessageReceipt"]] = relationship(
        "MessageReceipt",
        back_populates="message",
        cascade="all, delete-orphan",
    )

    @property
    def recalled(self) -> bool:
        return bool((self.metadata_ or {}).get("recalled"))
