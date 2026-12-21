from __future__ import annotations

from typing import TYPE_CHECKING

from sqlalchemy import String
from sqlalchemy.orm import Mapped, mapped_column, relationship

from .base import AIEntityMixin, Base

if TYPE_CHECKING:
    from .conversation import Conversation
    from .conversation_member import ConversationMember
    from .message import Message
    from .message_receipt import MessageReceipt


class User(AIEntityMixin, Base):

    __tablename__ = "users"

    phone: Mapped[str] = mapped_column(
        String(20), unique=True, nullable=False, index=True
    )
    display_name: Mapped[str] = mapped_column(String(100), nullable=False)
    avatar_url: Mapped[str | None] = mapped_column(String(500), nullable=True)
    status_text: Mapped[str | None] = mapped_column(String(255), nullable=True)
    password_hash: Mapped[str] = mapped_column(String(255), nullable=False)

    conversation_memberships: Mapped[list["ConversationMember"]] = relationship(
        "ConversationMember",
        back_populates="user",
        cascade="all, delete-orphan",
    )
    created_conversations: Mapped[list["Conversation"]] = relationship(
        "Conversation",
        back_populates="creator",
    )
    sent_messages: Mapped[list["Message"]] = relationship(
        "Message",
        back_populates="sender",
        cascade="all, delete-orphan",
    )
    message_receipts: Mapped[list["MessageReceipt"]] = relationship(
        "MessageReceipt",
        back_populates="user",
        cascade="all, delete-orphan",
    )
