from __future__ import annotations

from datetime import datetime, timezone
from uuid import UUID

from fastapi import HTTPException, status

from app.core.logger import service_boundary
from app.core.unit_of_work import UnitOfWork
from app.models.conversation import Conversation
from app.schemas.dto.conversation import (
    AddConversationMembersRequest,
    ConversationListItemResponse,
    ConversationMemberResponse,
    ConversationPeerResponse,
    ConversationResponse,
    CreateConversationRequest,
)
from app.schemas.dto.message import (
    MarkReadRequest,
    MarkReadResponse,
    MessageResponse,
)
from app.shared.enums import ConversationMemberRole, ConversationType

from .base import BaseService


class ConversationService(
    BaseService[Conversation, CreateConversationRequest, CreateConversationRequest]
):
    def __init__(self, uow: UnitOfWork) -> None:
        super().__init__(uow.conversations, uow)

    @service_boundary("Create conversation")
    def create_conversation(
        self, current_user_id: UUID, payload: CreateConversationRequest
    ) -> tuple[ConversationResponse, bool]:
        with self.uow:
            if payload.type is ConversationType.DIRECT:
                return self._create_direct(current_user_id, payload)
            return self._create_group(current_user_id, payload)

    @service_boundary("List conversations")
    def list_conversations(
        self, current_user_id: UUID
    ) -> list[ConversationListItemResponse]:
        with self.uow:
            summaries = self.uow.conversations.list_for_user(current_user_id)
            items: list[ConversationListItemResponse] = []
            for summary in summaries:
                item = ConversationListItemResponse.model_validate(
                    summary.conversation
                )
                if summary.last_message is not None:
                    item.last_message = MessageResponse.model_validate(
                        summary.last_message
                    )
                item.unread_count = summary.unread_count
                if summary.peer_user is not None:
                    item.peer_user = ConversationPeerResponse.model_validate(
                        summary.peer_user
                    )
                items.append(item)
            return items

    @service_boundary("Mark conversation as read")
    def mark_read(
        self,
        current_user_id: UUID,
        conversation_id: UUID,
        payload: MarkReadRequest,
    ) -> tuple[MarkReadResponse, list[UUID]]:
        with self.uow:
            self._get_for_user_or_404(conversation_id, current_user_id)
            target = self.uow.messages.get(payload.last_read_message_id)
            if target is None or target.conversation_id != conversation_id:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail="Message not found",
                )
            read_at = datetime.now(timezone.utc)
            self.uow.message_receipts.mark_read(
                target.id, current_user_id, read_at
            )
            self.uow.message_receipts.mark_read_through(
                conversation_id=conversation_id,
                user_id=current_user_id,
                server_time_ms=target.server_time_ms,
                message_id=target.id,
                read_at=read_at,
            )
            receipt = self.uow.message_receipts.get_receipt(
                target.id, current_user_id
            )
            members = self.uow.conversation_members.list_by_conversation(
                conversation_id
            )
            other_member_ids = [
                member.user_id
                for member in members
                if member.user_id != current_user_id
            ]
            return MarkReadResponse.model_validate(receipt), other_member_ids

    @service_boundary("Get conversation for user")
    def get_for_user(
        self, conversation_id: UUID, user_id: UUID
    ) -> ConversationResponse:
        with self.uow:
            conversation = self._get_for_user_or_404(conversation_id, user_id)
            return ConversationResponse.model_validate(conversation)

    @service_boundary("List conversation members")
    def list_members(
        self, current_user_id: UUID, conversation_id: UUID
    ) -> list[ConversationMemberResponse]:
        with self.uow:
            self._get_for_user_or_404(conversation_id, current_user_id)
            return self._build_member_responses(conversation_id)

    @service_boundary("Add conversation members")
    def add_members(
        self,
        current_user_id: UUID,
        conversation_id: UUID,
        payload: AddConversationMembersRequest,
    ) -> list[ConversationMemberResponse]:
        with self.uow:
            conversation = self._get_for_user_or_404(
                conversation_id, current_user_id
            )
            if conversation.type is not ConversationType.GROUP:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="Only group conversations support adding members",
                )
            found = self.uow.users.get_multi(
                filters={"id__in": payload.member_ids},
                limit=len(payload.member_ids),
            )
            if len(found) != len(payload.member_ids):
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail="User not found",
                )
            for member_id in payload.member_ids:
                if not self.uow.conversation_members.is_member(
                    conversation_id, member_id
                ):
                    self._add_member(
                        conversation_id,
                        member_id,
                        ConversationMemberRole.MEMBER,
                    )
            return self._build_member_responses(conversation_id)

    @service_boundary("Remove conversation member")
    def remove_member(
        self,
        current_user_id: UUID,
        conversation_id: UUID,
        target_user_id: UUID,
    ) -> None:
        with self.uow:
            conversation = self._get_for_user_or_404(
                conversation_id, current_user_id
            )
            if conversation.type is not ConversationType.GROUP:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="Only group conversations support removing members",
                )
            current_membership = self.uow.conversation_members.get_membership(
                conversation_id, current_user_id
            )
            target_membership = self.uow.conversation_members.get_membership(
                conversation_id, target_user_id
            )
            if target_membership is None:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail="Member not found",
                )
            if target_membership.role is ConversationMemberRole.OWNER:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="Group owner cannot be removed",
                )
            if (
                current_user_id != target_user_id
                and (
                    current_membership is None
                    or current_membership.role is not ConversationMemberRole.OWNER
                )
            ):
                raise HTTPException(
                    status_code=status.HTTP_403_FORBIDDEN,
                    detail="Only group owner can remove other members",
                )
            self.uow.conversation_members.remove_member(
                conversation_id, target_user_id
            )

    @service_boundary("Delete or leave group conversation")
    def delete_conversation(
        self, current_user_id: UUID, conversation_id: UUID
    ) -> None:
        with self.uow:
            conversation = self._get_for_user_or_404(
                conversation_id, current_user_id
            )
            if conversation.type is not ConversationType.GROUP:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="Only group conversations can be deleted",
                )
            membership = self.uow.conversation_members.get_membership(
                conversation_id, current_user_id
            )
            if (
                membership is not None
                and membership.role is ConversationMemberRole.OWNER
            ):
                self.uow.conversations.hard_delete(conversation_id)
            else:
                self.uow.conversation_members.remove_member(
                    conversation_id, current_user_id
                )

    def _build_member_responses(
        self, conversation_id: UUID
    ) -> list[ConversationMemberResponse]:
        members = self.uow.conversation_members.list_with_users(conversation_id)
        responses: list[ConversationMemberResponse] = []
        for member in members:
            user = member.user
            responses.append(
                ConversationMemberResponse(
                    user_id=member.user_id,
                    phone=user.phone if user is not None else None,
                    display_name=user.display_name if user is not None else "",
                    avatar_url=user.avatar_url if user is not None else None,
                    role=member.role,
                    joined_at=member.joined_at,
                )
            )
        return responses

    def _create_direct(
        self, current_user_id: UUID, payload: CreateConversationRequest
    ) -> tuple[ConversationResponse, bool]:
        peer_user_id = payload.peer_user_id
        assert peer_user_id is not None
        if peer_user_id == current_user_id:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Cannot create a direct conversation with yourself",
            )
        if self.uow.users.get(peer_user_id) is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="User not found",
            )
        self.uow.users.lock_by_ids([current_user_id, peer_user_id])
        existing = self.uow.conversations.get_direct_conversation(
            current_user_id, peer_user_id
        )
        if existing is not None:
            return ConversationResponse.model_validate(existing), False
        conversation = self.uow.conversations.create(
            {
                "type": ConversationType.DIRECT,
                "title": None,
                "created_by": current_user_id,
            }
        )
        self._add_member(
            conversation.id, current_user_id, ConversationMemberRole.OWNER
        )
        self._add_member(
            conversation.id, peer_user_id, ConversationMemberRole.MEMBER
        )
        return ConversationResponse.model_validate(conversation), True

    def _create_group(
        self, current_user_id: UUID, payload: CreateConversationRequest
    ) -> tuple[ConversationResponse, bool]:
        member_ids = [
            member_id
            for member_id in payload.member_ids
            if member_id != current_user_id
        ]
        if not member_ids:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="member_ids must include at least one other user",
            )
        found = self.uow.users.get_multi(
            filters={"id__in": member_ids},
            limit=len(member_ids),
        )
        if len(found) != len(member_ids):
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="User not found",
            )
        conversation = self.uow.conversations.create(
            {
                "type": ConversationType.GROUP,
                "title": payload.title,
                "created_by": current_user_id,
            }
        )
        self._add_member(
            conversation.id, current_user_id, ConversationMemberRole.OWNER
        )
        for member_id in member_ids:
            self._add_member(
                conversation.id, member_id, ConversationMemberRole.MEMBER
            )
        return ConversationResponse.model_validate(conversation), True

    def _add_member(
        self, conversation_id: UUID, user_id: UUID, role: ConversationMemberRole
    ) -> None:
        self.uow.conversation_members.create(
            {
                "conversation_id": conversation_id,
                "user_id": user_id,
                "role": role,
            }
        )

    def _get_for_user_or_404(
        self, conversation_id: UUID, user_id: UUID
    ) -> Conversation:
        conversation = self.uow.conversations.get_for_user(
            conversation_id, user_id
        )
        if conversation is None:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail="Conversation not found",
            )
        return conversation
