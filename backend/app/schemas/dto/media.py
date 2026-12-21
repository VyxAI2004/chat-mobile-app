from __future__ import annotations

from pydantic import BaseModel, Field


class MediaUploadResponse(BaseModel):
    url: str
    file_name: str
    mime_type: str
    size_bytes: int = Field(ge=0)
