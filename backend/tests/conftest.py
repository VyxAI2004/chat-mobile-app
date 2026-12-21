import os
from collections.abc import Iterator

import pytest
from fastapi import FastAPI
from fastapi.testclient import TestClient

os.environ.update(
    {
        "APP_ENV": "test",
        "APP_DEBUG": "false",
        "DB_USER": "test",
        "DB_PASSWORD": "test",
        "DB_HOST": "127.0.0.1",
        "DB_PORT": "5433",
        "DB_NAME": "chatapp_test",
        "FRONTEND_URL": "http://localhost",
        "DOMAIN_URL": "http://localhost",
        "ALLOWED_ORIGIN_REGEX": ".*",
        "JWT_SECRET_KEY": "test-access-secret",
        "JWT_REFRESH_SECRET_KEY": "test-refresh-secret",
        "JWT_ALGORITHM": "HS256",
        "JWT_ACCESS_TOKEN_EXPIRE_WEEKS": "1",
        "JWT_REFRESH_TOKEN_EXPIRE_WEEKS": "2",
    }
)


@pytest.fixture
def app() -> Iterator[FastAPI]:
    from main import app as fastapi_app

    original_overrides = fastapi_app.dependency_overrides.copy()
    fastapi_app.dependency_overrides.clear()
    yield fastapi_app
    fastapi_app.dependency_overrides.clear()
    fastapi_app.dependency_overrides.update(original_overrides)


@pytest.fixture
def client(app: FastAPI) -> Iterator[TestClient]:
    with TestClient(app) as test_client:
        yield test_client
