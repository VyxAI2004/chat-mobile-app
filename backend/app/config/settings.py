import logging
import os
from functools import lru_cache
from pathlib import Path

from pydantic_settings import BaseSettings, SettingsConfigDict
from sqlalchemy.engine import URL

logger = logging.getLogger(__name__)

BASE_DIR = Path(__file__).resolve().parents[2]
APP_ENV = os.getenv("APP_ENV", "dev").lower()


class Settings(BaseSettings):
    APP_ENV: str = "dev"
    APP_DEBUG: bool = False
    ADMIN_EMAILS: list[str] = []

    # Database
    DB_USER: str
    DB_PASSWORD: str
    DB_HOST: str
    DB_PORT: int
    DB_NAME: str
    DB_SSLMODE: str = ""

    # Security & CORS
    FRONTEND_URL: str
    DOMAIN_URL: str
    ALLOWED_ORIGIN_REGEX: str

    # JWT Authentication
    JWT_SECRET_KEY: str
    JWT_REFRESH_SECRET_KEY: str
    JWT_ALGORITHM: str
    JWT_ACCESS_TOKEN_EXPIRE_WEEKS: int
    JWT_REFRESH_TOKEN_EXPIRE_WEEKS: int

    # File upload configuration
    MAX_FILE_SIZE_BYTES: int = 100 * 1024 * 1024  # 100MB
    ALLOWED_FILE_TYPES: list[str] = [
        "image/jpeg",
        "image/png",
        "image/webp",
        "image/gif",
        "audio/mpeg",
        "audio/mp4",
        "audio/ogg",
        "audio/wav",
        "audio/x-wav",
        "audio/aac",
        "video/mp4",
        "application/msword",
        "application/pdf",
        "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
        "application/zip",
        "text/plain",
    ]
    ALLOWED_FILE_EXTENSIONS: list[str] = [
        ".jpg",
        ".jpeg",
        ".png",
        ".webp",
        ".gif",
        ".mp3",
        ".m4a",
        ".ogg",
        ".wav",
        ".aac",
        ".mp4",
        ".pdf",
        ".docx",
        ".txt",
        ".zip",
    ]

    @property
    def DATABASE_URL(self) -> str:
        query = {"sslmode": self.DB_SSLMODE} if self.DB_SSLMODE else {}
        return URL.create(
            "postgresql+psycopg",
            username=self.DB_USER,
            password=self.DB_PASSWORD,
            host=self.DB_HOST,
            port=self.DB_PORT,
            database=self.DB_NAME,
            query=query,
        ).render_as_string(hide_password=False)

    model_config = SettingsConfigDict(
        env_file=str(BASE_DIR / (".env.test" if APP_ENV == "test" else ".env")),
        env_file_encoding="utf-8",
        extra="ignore",
        case_sensitive=True,
    )


@lru_cache
def get_settings() -> Settings:
    return Settings()  # type: ignore[call-arg]


settings = get_settings()
