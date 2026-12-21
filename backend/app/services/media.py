from __future__ import annotations

import uuid
from pathlib import Path

from fastapi import HTTPException, status

from app.config.settings import settings
from app.core.logger import service_boundary
from app.core.validators import validate_file_size, validate_file_type
from app.schemas.dto.media import MediaUploadResponse


class MediaService:
    def __init__(self, upload_dir: Path) -> None:
        self.upload_dir = upload_dir

    @service_boundary("Upload media")
    def upload(
        self, *, file_name: str, mime_type: str, data: bytes
    ) -> MediaUploadResponse:
        validate_file_size(len(data))
        validate_file_type(data, file_name)
        if mime_type not in settings.ALLOWED_FILE_TYPES:
            raise HTTPException(
                status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
                detail=f"Unsupported media type: {mime_type}",
            )
        suffix = Path(file_name).suffix.lower()
        stored_name = f"{uuid.uuid4()}{suffix}"
        self.upload_dir.mkdir(parents=True, exist_ok=True)
        (self.upload_dir / stored_name).write_bytes(data)
        return MediaUploadResponse(
            url=f"media/{stored_name}",
            file_name=file_name,
            mime_type=mime_type,
            size_bytes=len(data),
        )
