from __future__ import annotations

import re
from typing import Annotated

from fastapi import APIRouter, Depends, File, HTTPException, UploadFile, status
from fastapi.responses import FileResponse

from app.api.dependencies.security import CurrentUser, get_current_user
from app.api.dependencies.services import (
    ConversationServiceDep,
    MediaServiceDep,
    MessageServiceDep,
    UserServiceDep,
)
from app.config.settings import settings
from app.schemas.dto.media import MediaUploadResponse

router = APIRouter(prefix="/media", tags=["media"])

_STORED_NAME_PATTERN = re.compile(
    r"^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\.[a-z0-9]{1,10}$"
)


@router.post(
    "/upload",
    response_model=MediaUploadResponse,
    status_code=201,
    dependencies=[Depends(get_current_user)],
)
async def upload_media(
    file: Annotated[UploadFile, File()],
    service: MediaServiceDep,
) -> MediaUploadResponse:
    try:
        data = await file.read(settings.MAX_FILE_SIZE_BYTES + 1)
        return service.upload(
            file_name=file.filename or "upload",
            mime_type=file.content_type or "application/octet-stream",
            data=data,
        )
    finally:
        await file.close()


@router.get("/{stored_name}")
def download_media(
    stored_name: str,
    current_user: CurrentUser,
    media_service: MediaServiceDep,
    message_service: MessageServiceDep,
    conversation_service: ConversationServiceDep,
    user_service: UserServiceDep,
) -> FileResponse:
    if not _STORED_NAME_PATTERN.match(stored_name):
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Media not found",
        )
    media_url = f"media/{stored_name}"
    message = message_service.get_by_media_url(media_url)
    if message is not None:
        conversation_service.get_for_user(message.conversation_id, current_user.id)
    elif not user_service.has_avatar_url(media_url):
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Media not found",
        )
    file_path = media_service.upload_dir / stored_name
    if not file_path.is_file():
        raise HTTPException(
            status_code=status.HTTP_404_NOT_FOUND,
            detail="Media not found",
        )
    return FileResponse(file_path)
