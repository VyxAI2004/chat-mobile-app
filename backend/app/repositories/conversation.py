from __future__ import annotations

from dataclasses import dataclass
from uuid import UUID

from sqlalchemy import desc, func, select
from sqlalchemy.orm import Session, aliased

from app.models.conversation import Conversation
from app.models.conversation_member import ConversationMember
from app.models.message import Message
from app.models.message_receipt import MessageReceipt
from app.models.user import User
from app.schemas.dto.conversation import CreateConversationRequest
from app.shared.enums import ConversationType

from .base import BaseRepository


@dataclass(frozen=True)
class ConversationSummary:
    conversation: Conversation
    last_message: Message | None
    unread_count: int
    peer_user: User | None


class ConversationRepository(
    BaseRepository[Conversation, CreateConversationRequest, CreateConversationRequest]
):
    def __init__(self, db: Session) -> None:
        super().__init__(Conversation, db)

    def get_for_user(
        self, conversation_id: UUID, user_id: UUID
    ) -> Conversation | None:
        stmt = (
            self._get_query()
            .join(
                ConversationMember,
                ConversationMember.conversation_id == Conversation.id,
            )
            .where(
                Conversation.id == conversation_id,
                ConversationMember.user_id == user_id,
            )
        )
        return self.db.execute(stmt).scalars().first()

    def get_direct_conversation(
        self, user_id: UUID, peer_user_id: UUID
    ) -> Conversation | None:
        first_member = aliased(ConversationMember)
        second_member = aliased(ConversationMember)
        stmt = (
            self._get_query()
            .join(
                first_member,
                first_member.conversation_id == Conversation.id,
            )
            .join(
                second_member,
                second_member.conversation_id == Conversation.id,
            )
            .where(
                Conversation.type == ConversationType.DIRECT,
                first_member.user_id == user_id,
                second_member.user_id == peer_user_id,
            )
        )
        return self.db.execute(stmt).scalars().first()

    def list_for_user(self, user_id: UUID) -> list[ConversationSummary]:
        conversations = self._list_conversations(user_id)
        if not conversations:
            return []
        conversation_ids = [conversation.id for conversation in conversations]
        last_by_conversation = self._latest_messages(conversation_ids)
        unread_by_conversation = self._unread_counts(conversation_ids, user_id)
        peer_by_conversation = self._direct_peers(conversation_ids, user_id)
        summaries = [
            ConversationSummary(
                conversation=conversation,
                last_message=last_by_conversation.get(conversation.id),
                unread_count=unread_by_conversation.get(conversation.id, 0),
                peer_user=peer_by_conversation.get(conversation.id),
            )
            for conversation in conversations
        ]
        summaries.sort(key=self._summary_sort_key, reverse=True)
        return summaries

    def _list_conversations(self, user_id: UUID) -> list[Conversation]:
        stmt = (
            self._get_query()
            .join(
                ConversationMember,
                ConversationMember.conversation_id == Conversation.id,
            )
            .where(ConversationMember.user_id == user_id)
        )
        return list(self.db.execute(stmt).scalars().all())

    def _direct_peers(
        self, conversation_ids: list[UUID], user_id: UUID
    ) -> dict[UUID, User]:
        stmt = (
            select(ConversationMember.conversation_id, User)
            .join(
                Conversation,
                Conversation.id == ConversationMember.conversation_id,
            )
            .join(User, User.id == ConversationMember.user_id)
            .where(
                Conversation.id.in_(conversation_ids),
                Conversation.type == ConversationType.DIRECT,
                ConversationMember.user_id != user_id,
            )
        )
        return {
            conversation_id: user
            for conversation_id, user in self.db.execute(stmt).all()
        }

    def _latest_messages(
        self, conversation_ids: list[UUID]
    ) -> dict[UUID, Message]:
        stmt = (
            select(Message)
            .where(
                Message.conversation_id.in_(conversation_ids),
                Message.is_deleted.is_(False),
            )
            .order_by(
                Message.conversation_id.asc(),
                desc(Message.server_time_ms),
                desc(Message.id),
            )
        )
        latest: dict[UUID, Message] = {}
        for message in self.db.execute(stmt).scalars().all():
            latest.setdefault(message.conversation_id, message)
        return latest

    def _unread_counts(
        self, conversation_ids: list[UUID], user_id: UUID
    ) -> dict[UUID, int]:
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
            select(Message.conversation_id, func.count(Message.id))
            .select_from(Message)
            .where(
                Message.conversation_id.in_(conversation_ids),
                Message.sender_id != user_id,
                Message.is_deleted.is_(False),
                ~read_receipt,
            )
            .group_by(Message.conversation_id)
        )
        return {
            conversation_id: count
            for conversation_id, count in self.db.execute(stmt).all()
        }

    @staticmethod
    def _summary_sort_key(summary: ConversationSummary) -> int:
        if summary.last_message is not None:
            return summary.last_message.server_time_ms
        created_at = summary.conversation.created_at
        return int(created_at.timestamp() * 1000) if created_at else 0
