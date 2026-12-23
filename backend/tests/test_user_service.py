from __future__ import annotations

from types import SimpleNamespace
from unittest.mock import MagicMock
from uuid import uuid4

import pytest
from fastapi import HTTPException

from app.core.security import get_password_hash, verify_password
from app.schemas.dto.user import ChangePasswordRequest
from app.services.user import UserService


def _make_uow(user: object | None) -> MagicMock:
    uow = MagicMock()
    uow.__enter__.return_value = uow
    uow.__exit__.return_value = False
    uow.users.get.return_value = user
    return uow


def test_change_password_updates_hash() -> None:
    user = SimpleNamespace(
        id=uuid4(),
        password_hash=get_password_hash("oldsecret123"),
    )
    uow = _make_uow(user)
    service = UserService(uow)

    service.change_password(
        user.id,
        ChangePasswordRequest(
            current_password="oldsecret123",
            new_password="newsecret456",
        ),
    )

    uow.users.update.assert_called_once()
    updated_data = uow.users.update.call_args.args[1]
    assert verify_password("newsecret456", updated_data["password_hash"])


def test_change_password_rejects_wrong_current_password() -> None:
    user = SimpleNamespace(
        id=uuid4(),
        password_hash=get_password_hash("oldsecret123"),
    )
    uow = _make_uow(user)
    service = UserService(uow)

    with pytest.raises(HTTPException) as exc_info:
        service.change_password(
            user.id,
            ChangePasswordRequest(
                current_password="wrongpassword",
                new_password="newsecret456",
            ),
        )

    assert exc_info.value.status_code == 400
    uow.users.update.assert_not_called()


def test_change_password_rejects_same_password() -> None:
    user = SimpleNamespace(
        id=uuid4(),
        password_hash=get_password_hash("samepassword"),
    )
    uow = _make_uow(user)
    service = UserService(uow)

    with pytest.raises(HTTPException) as exc_info:
        service.change_password(
            user.id,
            ChangePasswordRequest(
                current_password="samepassword",
                new_password="samepassword",
            ),
        )

    assert exc_info.value.status_code == 400
    uow.users.update.assert_not_called()


def test_has_avatar_url_returns_true_when_user_exists() -> None:
    user = SimpleNamespace(id=uuid4(), avatar_url="media/abc.jpg")
    uow = _make_uow(user)
    uow.users.get_by_avatar_url.return_value = user
    service = UserService(uow)

    assert service.has_avatar_url("media/abc.jpg") is True
    uow.users.get_by_avatar_url.return_value = None
    assert service.has_avatar_url("media/missing.jpg") is False
