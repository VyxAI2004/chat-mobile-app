import io
import zipfile

import pytest
from fastapi import HTTPException

from app.core.validators import validate_file_size, validate_file_type


def _docx_bytes() -> bytes:
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w") as archive:
        archive.writestr("[Content_Types].xml", "<Types/>")
        archive.writestr("word/document.xml", "<document/>")
    return output.getvalue()


def _zip_bytes() -> bytes:
    output = io.BytesIO()
    with zipfile.ZipFile(output, "w") as archive:
        archive.writestr("content.txt", "hello")
    return output.getvalue()


@pytest.mark.parametrize(
    ("filename", "mime_type", "content"),
    [
        ("image.jpg", "image/jpeg", b"\xff\xd8\xffdata"),
        ("image.png", "image/png", b"\x89PNG\r\n\x1a\ndata"),
        ("image.webp", "image/webp", b"RIFF0000WEBPdata"),
        ("image.gif", "image/gif", b"GIF89adata"),
        ("voice.mp3", "audio/mpeg", b"ID3data"),
        ("voice.m4a", "audio/mp4", b"\x00\x00\x00\x18ftypM4A "),
        ("voice.ogg", "audio/ogg", b"OggSdata"),
        ("voice.wav", "audio/wav", b"RIFF0000WAVEdata"),
        ("voice.aac", "audio/aac", b"\xff\xf1data"),
        ("video.mp4", "video/mp4", b"\x00\x00\x00\x18ftypisom"),
        ("file.pdf", "application/pdf", b"%PDF-1.7\n"),
        ("file.doc", "application/msword", b"\xd0\xcf\x11\xe0\xa1\xb1\x1a\xe1"),
        (
            "file.docx",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
            _docx_bytes(),
        ),
        ("file.txt", "text/plain", b"plain text"),
        ("file.zip", "application/zip", _zip_bytes()),
    ],
)
def test_accepts_allowed_file_content(
    filename: str, mime_type: str, content: bytes
) -> None:
    validate_file_type(content, filename, mime_type)


def test_rejects_content_that_does_not_match_extension() -> None:
    with pytest.raises(HTTPException) as error:
        validate_file_type(b"not a png", "image.png", "image/png")

    assert error.value.status_code == 415


def test_rejects_mime_type_that_does_not_match_extension() -> None:
    with pytest.raises(HTTPException) as error:
        validate_file_type(b"\x89PNG\r\n\x1a\n", "image.png", "image/jpeg")

    assert error.value.status_code == 415


def test_rejects_invalid_docx_archive() -> None:
    with pytest.raises(HTTPException) as error:
        validate_file_type(
            _zip_bytes(),
            "file.docx",
            "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        )

    assert error.value.status_code == 415


def test_file_size_limit_is_enforced() -> None:
    validate_file_size(10, max_size=10)

    with pytest.raises(HTTPException) as error:
        validate_file_size(11, max_size=10)

    assert error.value.status_code == 413
