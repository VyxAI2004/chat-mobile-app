from __future__ import annotations

import time
from uuid import UUID

from fastapi import HTTPException, status
from sqlalchemy.exc import IntegrityError

from app.core.logger import service_boundary
from app.core.unit_of_work import UnitOfWork
from app.models.message import Message
from app.schemas.dto.message import CreateMessageRequest, MessageResponse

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
    ) -> tuple[MessageResponse, bool, list[UUID]]:
        with self.uow:
            self._get_conversation_for_user(conversation_id, current_user_id)
            client_id = str(payload.client_id)
            existing = self.uow.messages.get_by_client_id(client_id)
            if existing is not None:
                self._validate_duplicate(
                    existing, conversation_id, current_user_id
                )
                return MessageResponse.model_validate(existing), False, []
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
                return MessageResponse.model_validate(existing), False, []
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
            return MessageResponse.model_validate(message), True, recipient_ids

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

    @service_boundary("Get message by media url")
    def get_by_media_url(self, media_url: str) -> MessageResponse | None:
        with self.uow:
            message = self.uow.messages.get_by_media_url(media_url)
            if message is None:
                return None
            return MessageResponse.model_validate(message)

    def _get_conversation_for_user(
        self, conversation_id: UUID, user_id: UUID
    ) -> None:
        if (
            self.uow.conversations.get_for_user(conversation_id, user_id)
            is None
        ):
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Conversation not found",
            )
