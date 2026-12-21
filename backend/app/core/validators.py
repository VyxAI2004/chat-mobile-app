import io
import zipfile
from pathlib import Path

from fastapi import HTTPException, status

from app.config.settings import settings

_MIME_TYPES_BY_EXTENSION = {
    ".jpg": {"image/jpeg"},
    ".jpeg": {"image/jpeg"},
    ".png": {"image/png"},
    ".webp": {"image/webp"},
    ".gif": {"image/gif"},
    ".mp3": {"audio/mpeg"},
    ".m4a": {"audio/mp4"},
    ".ogg": {"audio/ogg"},
    ".wav": {"audio/wav", "audio/x-wav"},
    ".aac": {"audio/aac"},
    ".mp4": {"video/mp4"},
    ".pdf": {"application/pdf"},
    ".doc": {"application/msword"},
    ".docx": {
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document"
    },
    ".txt": {"text/plain"},
    ".zip": {"application/zip"},
}


def validate_file_size(file_size: int, max_size: int | None = None) -> None:
    if max_size is None:
        max_size = settings.MAX_FILE_SIZE_BYTES

    if file_size > max_size:
        max_size_mb = max_size / (1024 * 1024)
        raise HTTPException(
            status_code=status.HTTP_413_CONTENT_TOO_LARGE,
            detail=f"File size exceeds maximum allowed size of {max_size_mb:.0f}MB",
        )

    if file_size == 0:
        raise HTTPException(
            status_code=status.HTTP_400_BAD_REQUEST,
            detail="File is empty",
        )


def validate_file_type(
    file_bytes: bytes,
    filename: str,
    mime_type: str,
) -> None:
    extension = Path(filename).suffix.lower()
    expected_mime_types = _MIME_TYPES_BY_EXTENSION.get(extension)
    if expected_mime_types is None:
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail=f"File extension {extension} is not allowed",
        )

    if mime_type not in settings.ALLOWED_FILE_TYPES:
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail=f"Unsupported media type: {mime_type}",
        )

    if mime_type not in expected_mime_types:
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail="File extension and media type do not match",
        )

    if not _has_valid_content(file_bytes, extension):
        raise HTTPException(
            status_code=status.HTTP_415_UNSUPPORTED_MEDIA_TYPE,
            detail="File content does not match its extension",
        )


def _has_valid_content(file_bytes: bytes, extension: str) -> bool:
    if extension in {".jpg", ".jpeg"}:
        return file_bytes.startswith(b"\xff\xd8\xff")
    if extension == ".png":
        return file_bytes.startswith(b"\x89PNG\r\n\x1a\n")
    if extension == ".webp":
        return (
            len(file_bytes) >= 12
            and file_bytes.startswith(b"RIFF")
            and file_bytes[8:12] == b"WEBP"
        )
    if extension == ".gif":
        return file_bytes.startswith((b"GIF87a", b"GIF89a"))
    if extension == ".mp3":
        return _is_mp3(file_bytes)
    if extension == ".m4a" or extension == ".mp4":
        return len(file_bytes) >= 12 and file_bytes[4:8] == b"ftyp"
    if extension == ".ogg":
        return file_bytes.startswith(b"OggS")
    if extension == ".wav":
        return (
            len(file_bytes) >= 12
            and file_bytes.startswith(b"RIFF")
            and file_bytes[8:12] == b"WAVE"
        )
    if extension == ".aac":
        return (
            len(file_bytes) >= 2
            and file_bytes[0] == 0xFF
            and (file_bytes[1] & 0xF6) == 0xF0
        )
    if extension == ".pdf":
        return file_bytes.startswith(b"%PDF-")
    if extension == ".doc":
        return file_bytes.startswith(b"\xd0\xcf\x11\xe0\xa1\xb1\x1a\xe1")
    if extension == ".docx":
        return _is_docx(file_bytes)
    if extension == ".zip":
        return zipfile.is_zipfile(io.BytesIO(file_bytes))
    if extension == ".txt":
        if b"\x00" in file_bytes:
            return False
        try:
            file_bytes.decode("utf-8")
        except UnicodeDecodeError:
            return False
        return True
    return False


def _is_mp3(file_bytes: bytes) -> bool:
    if file_bytes.startswith(b"ID3"):
        return True
    return (
        len(file_bytes) >= 2
        and file_bytes[0] == 0xFF
        and (file_bytes[1] & 0xE0) == 0xE0
        and (file_bytes[1] & 0x06) != 0
    )


def _is_docx(file_bytes: bytes) -> bool:
    try:
        with zipfile.ZipFile(io.BytesIO(file_bytes)) as archive:
            entries = set(archive.namelist())
    except zipfile.BadZipFile:
        return False
    return {
        "[Content_Types].xml",
        "word/document.xml",
    }.issubset(entries)
