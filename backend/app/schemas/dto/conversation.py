from __future__ import annotations

from datetime import datetime
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, field_validator, model_validator

from app.shared.enums import ConversationMemberRole, ConversationType

from .message import MessageResponse


class CreateConversationRequest(BaseModel):
    type: ConversationType = ConversationType.DIRECT
    peer_user_id: UUID | None = None
    title: str | None = Field(default=None, max_length=255)
    member_ids: list[UUID] = Field(default_factory=list)

    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)

    @field_validator("member_ids", mode="before")
    @classmethod
    def deduplicate_member_ids(cls, value: object) -> object:
        if isinstance(value, (list, tuple)):
            seen: set[object] = set()
            unique: list[object] = []
            for item in value:
                if item not in seen:
                    seen.add(item)
                    unique.append(item)
            return unique
        return value

    @model_validator(mode="after")
    def validate_fields_for_type(self) -> "CreateConversationRequest":
        if self.type is ConversationType.DIRECT:
            if self.peer_user_id is None:
                raise ValueError("peer_user_id is required for DIRECT conversations")
            if self.member_ids:
                raise ValueError("member_ids must be empty for DIRECT conversations")
        else:
            if not self.title:
                raise ValueError("title is required for GROUP conversations")
            if self.peer_user_id is not None:
                raise ValueError("peer_user_id must not be used for GROUP conversations")
            if not self.member_ids:
                raise ValueError("member_ids is required for GROUP conversations")
        return self


class ConversationResponse(BaseModel):
    id: UUID
    type: ConversationType
    title: str | None = None
    created_by: UUID
    created_at: datetime

    model_config = ConfigDict(from_attributes=True)


class ConversationPeerResponse(BaseModel):
    id: UUID
    phone: str | None = None
    display_name: str
    avatar_url: str | None = None

    model_config = ConfigDict(from_attributes=True)


class ConversationListItemResponse(ConversationResponse):
    last_message: MessageResponse | None = None
    unread_count: int = 0
    peer_user: ConversationPeerResponse | None = None


class ConversationMemberResponse(BaseModel):
    user_id: UUID
    phone: str | None = None
    display_name: str
    avatar_url: str | None = None
    role: ConversationMemberRole
    joined_at: datetime

    model_config = ConfigDict(from_attributes=True)


class AddConversationMembersRequest(BaseModel):
    member_ids: list[UUID] = Field(min_length=1)

    model_config = ConfigDict(extra="forbid")

    @field_validator("member_ids", mode="before")
    @classmethod
    def deduplicate_member_ids(cls, value: object) -> object:
        if isinstance(value, (list, tuple)):
            seen: set[object] = set()
            unique: list[object] = []
            for item in value:
                if item not in seen:
                    seen.add(item)
                    unique.append(item)
            return unique
        return value
