from __future__ import annotations

from pathlib import Path
from typing import Annotated

from fastapi import Depends
from sqlalchemy.orm import Session

from app.core.database import get_db
from app.core.unit_of_work import UnitOfWork
from app.services import (
    AuthService,
    ConversationService,
    MediaService,
    MessageService,
    UserService,
)

UPLOAD_DIR = Path(__file__).resolve().parents[3] / "storage" / "uploads"


def get_uow(db: Annotated[Session, Depends(get_db)]) -> UnitOfWork:
    return UnitOfWork(db)


def get_auth_service(
    uow: Annotated[UnitOfWork, Depends(get_uow)],
) -> AuthService:
    return AuthService(uow)


def get_user_service(
    uow: Annotated[UnitOfWork, Depends(get_uow)],
) -> UserService:
    return UserService(uow)


def get_conversation_service(
    uow: Annotated[UnitOfWork, Depends(get_uow)],
) -> ConversationService:
    return ConversationService(uow)


def get_message_service(
    uow: Annotated[UnitOfWork, Depends(get_uow)],
) -> MessageService:
    return MessageService(uow)


def get_media_service() -> MediaService:
    return MediaService(UPLOAD_DIR)


AuthServiceDep = Annotated[AuthService, Depends(get_auth_service)]
UserServiceDep = Annotated[UserService, Depends(get_user_service)]
ConversationServiceDep = Annotated[
    ConversationService, Depends(get_conversation_service)
]
MessageServiceDep = Annotated[MessageService, Depends(get_message_service)]
MediaServiceDep = Annotated[MediaService, Depends(get_media_service)]
