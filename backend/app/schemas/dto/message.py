from __future__ import annotations

from datetime import datetime
from uuid import UUID

from pydantic import BaseModel, ConfigDict, Field, model_validator

from app.shared.enums import MessageType


class CreateMessageRequest(BaseModel):
    client_id: UUID
    type: MessageType = MessageType.TEXT
    text: str | None = Field(default=None, max_length=10000)
    media_url: str | None = Field(default=None, max_length=500)
    file_name: str | None = Field(default=None, max_length=255)
    mime_type: str | None = Field(default=None, max_length=100)
    duration_ms: int | None = Field(default=None, ge=0)
    latitude: float | None = Field(default=None, ge=-90, le=90)
    longitude: float | None = Field(default=None, ge=-180, le=180)

    model_config = ConfigDict(extra="forbid", str_strip_whitespace=True)

    @model_validator(mode="after")
    def validate_fields_for_type(self) -> "CreateMessageRequest":
        if self.type is MessageType.TEXT and not self.text:
            raise ValueError("text is required for TEXT messages")
        if self.type in (MessageType.IMAGE, MessageType.AUDIO, MessageType.FILE):
            if not self.media_url:
                raise ValueError(f"media_url is required for {self.type.value} messages")
        if self.type is MessageType.LOCATION:
            if self.latitude is None or self.longitude is None:
                raise ValueError("latitude and longitude are required for LOCATION messages")
        return self


class MessageResponse(BaseModel):
    id: UUID
    client_id: str
    conversation_id: UUID
    sender_id: UUID
    type: MessageType
    text: str | None = None
    media_url: str | None = None
    file_name: str | None = None
    mime_type: str | None = None
    duration_ms: int | None = None
    latitude: float | None = None
    longitude: float | None = None
    server_time_ms: int
    created_at: datetime
    read_by_peer: bool = False
    recalled: bool = False

    model_config = ConfigDict(from_attributes=True)


class MarkReadRequest(BaseModel):
    last_read_message_id: UUID

    model_config = ConfigDict(extra="forbid")


class MarkReadResponse(BaseModel):
    message_id: UUID
    user_id: UUID
    delivered_at: datetime | None = None
    read_at: datetime | None = None

    model_config = ConfigDict(from_attributes=True)
