from contextlib import nullcontext
from types import SimpleNamespace

import pytest
from fastapi import HTTPException
from sqlalchemy.exc import IntegrityError

from app.schemas.dto.auth import RegisterRequest
from app.services.auth import AuthService


class _Users:
    def __init__(self):
        self.lookup_count = 0
        self.existing_user = SimpleNamespace(id="existing-user")

    def get_by_phone(self, phone):
        self.lookup_count += 1
        if self.lookup_count == 1:
            return None
        return self.existing_user

    def create(self, values):
        raise IntegrityError("insert", {}, RuntimeError("unique phone"))


class _UnitOfWork:
    def __init__(self):
        self.users = _Users()
        self.db = SimpleNamespace(begin_nested=lambda: nullcontext())

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        return False


def test_concurrent_duplicate_registration_returns_conflict(monkeypatch) -> None:
    from app.services import auth

    monkeypatch.setattr(auth, "get_password_hash", lambda password: "hash")
    service = AuthService(_UnitOfWork())

    with pytest.raises(HTTPException) as error:
        service.register(
            RegisterRequest(
                phone="+84901234567",
                password="valid-password",
                display_name="Test User",
            )
        )

    assert error.value.status_code == 409
