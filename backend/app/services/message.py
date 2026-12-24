from __future__ import annotations

import time
from datetime import datetime, timezone
from uuid import UUID

from fastapi import HTTPException, status
from sqlalchemy.exc import IntegrityError

from app.core.logger import service_boundary
from app.core.unit_of_work import UnitOfWork
from app.models.conversation import Conversation
from app.models.message import Message
from app.schemas.dto.message import (
    CreateMessageRequest,
    MarkReadResponse,
    MessageResponse,
)
from app.shared.enums import ConversationType, MessageType

from .base import BaseService


class MessageService(
    BaseService[Message, CreateMessageRequest, CreateMessageRequest]
):
    def __init__(self, uow: UnitOfWork) -> None:
        super().__init__(uow.messages, uow)

    @service_boundary("Send message")
    def send_message(
        self,
        current_user_id: UUID,
        conversation_id: UUID,
        payload: CreateMessageRequest,
    ) -> tuple[MessageResponse, bool, list[UUID], MarkReadResponse | None]:
        with self.uow:
            conversation = self._get_conversation_for_user(
                conversation_id, current_user_id
            )
            client_id = str(payload.client_id)
            existing = self.uow.messages.get_by_client_id(client_id)
            if existing is not None:
                self._validate_duplicate(
                    existing, conversation_id, current_user_id
                )
                return MessageResponse.model_validate(existing), False, [], None

            read_receipt = self._mark_previous_direct_messages_read(
                conversation,
                conversation_id,
                current_user_id,
            )
            try:
                with self.uow.db.begin_nested():
                    message = self.uow.messages.create(
                        {
                            "client_id": client_id,
                            "conversation_id": conversation_id,
                            "sender_id": current_user_id,
                            "type": payload.type,
                            "text": payload.text,
                            "media_url": payload.media_url,
                            "file_name": payload.file_name,
                            "mime_type": payload.mime_type,
                            "duration_ms": payload.duration_ms,
                            "latitude": payload.latitude,
                            "longitude": payload.longitude,
                            "server_time_ms": int(time.time() * 1000),
                        }
                    )
            except IntegrityError:
                existing = self.uow.messages.get_by_client_id(client_id)
                if existing is None:
                    raise
                self._validate_duplicate(
                    existing, conversation_id, current_user_id
                )
                return MessageResponse.model_validate(existing), False, [], None
            members = self.uow.conversation_members.list_by_conversation(
                conversation_id
            )
            recipient_ids = [
                member.user_id
                for member in members
                if member.user_id != current_user_id
            ]
            for recipient_id in recipient_ids:
                self.uow.message_receipts.create(
                    {
                        "message_id": message.id,
                        "user_id": recipient_id,
                        "delivered_at": None,
                        "read_at": None,
                    }
                )
            return (
                MessageResponse.model_validate(message),
                True,
                recipient_ids,
                read_receipt,
            )

    def _mark_previous_direct_messages_read(
        self,
        conversation: Conversation,
        conversation_id: UUID,
        current_user_id: UUID,
    ) -> MarkReadResponse | None:
        if conversation.type is not ConversationType.DIRECT:
            return None

        latest_message = self.uow.messages.get_latest(conversation_id)
        if latest_message is None or latest_message.sender_id == current_user_id:
            return None

        read_at = datetime.now(timezone.utc)
        self.uow.message_receipts.mark_read(
            latest_message.id,
            current_user_id,
            read_at,
        )
        self.uow.message_receipts.mark_read_through(
            conversation_id=conversation_id,
            user_id=current_user_id,
            server_time_ms=latest_message.server_time_ms,
            message_id=latest_message.id,
            read_at=read_at,
        )
        receipt = self.uow.message_receipts.get_receipt(
            latest_message.id,
            current_user_id,
        )
        if receipt is None:
            raise RuntimeError("Read receipt was not persisted.")
        return MarkReadResponse.model_validate(receipt)

    @staticmethod
    def _validate_duplicate(
        existing: Message, conversation_id: UUID, sender_id: UUID
    ) -> None:
        if (
            existing.conversation_id != conversation_id
            or existing.sender_id != sender_id
        ):
            raise HTTPException(
                status_code=status.HTTP_409_CONFLICT,
                detail="client_id already used",
            )

    @service_boundary("List messages")
    def list_messages(
        self,
        current_user_id: UUID,
        conversation_id: UUID,
        *,
        before_ms: int | None = None,
        before_id: UUID | None = None,
        limit: int = 50,
    ) -> list[MessageResponse]:
        with self.uow:
            self._get_conversation_for_user(conversation_id, current_user_id)
            messages = self.uow.messages.list_before(
                conversation_id,
                before_ms=before_ms,
                before_id=before_id,
                limit=max(1, min(limit, 100)),
            )
            read_message_ids = (
                self.uow.message_receipts.list_read_message_ids_for_other_users(
                    [message.id for message in messages],
                    current_user_id,
                )
            )
            responses: list[MessageResponse] = []
            for message in messages:
                response = MessageResponse.model_validate(message)
                if message.sender_id == current_user_id:
                    response.read_by_peer = message.id in read_message_ids
                responses.append(response)
            return responses

    @service_boundary("Recall message")
    def recall_message(
        self,
        current_user_id: UUID,
        conversation_id: UUID,
        message_id: UUID,
    ) -> tuple[MessageResponse, list[UUID]]:
        with self.uow:
            self._get_conversation_for_user(conversation_id, current_user_id)
            message = self.uow.messages.get(message_id)
            if message is None or message.conversation_id != conversation_id:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail="Message not found",
                )
            if message.sender_id != current_user_id:
                raise HTTPException(
                    status_code=status.HTTP_403_FORBIDDEN,
                    detail="Only the sender can recall this message",
                )

            if not message.recalled:
                meta = dict(message.metadata_ or {})
                meta["recalled"] = True
                meta["recalled_at_ms"] = int(time.time() * 1000)
                message.type = MessageType.TEXT
                message.text = None
                message.media_url = None
                message.file_name = None
                message.mime_type = None
                message.duration_ms = None
                message.latitude = None
                message.longitude = None
                message.metadata_ = meta
                self.uow.db.flush()

            members = self.uow.conversation_members.list_by_conversation(
                conversation_id
            )
            recipient_ids = [
                member.user_id
                for member in members
                if member.user_id != current_user_id
            ]
            return MessageResponse.model_validate(message), recipient_ids

    @service_boundary("Get message by media url")
    def get_by_media_url(self, media_url: str) -> MessageResponse | None:
        with self.uow:
            message = self.uow.messages.get_by_media_url(media_url)
            if message is None:
                return None
            return MessageResponse.model_validate(message)

    def _get_conversation_for_user(
        self, conversation_id: UUID, user_id: UUID
    ) -> Conversation:
        conversation = self.uow.conversations.get_for_user(conversation_id, user_id)
        if conversation is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Conversation not found",
            )
        return conversation
