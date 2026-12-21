from __future__ import annotations

from enum import Enum


class ConversationType(str, Enum):
    DIRECT = "DIRECT"
    GROUP = "GROUP"


class ConversationMemberRole(str, Enum):
    OWNER = "OWNER"
    MEMBER = "MEMBER"


class MessageType(str, Enum):
    TEXT = "TEXT"
    IMAGE = "IMAGE"
    AUDIO = "AUDIO"
    FILE = "FILE"
    LOCATION = "LOCATION"
