from types import SimpleNamespace
from uuid import uuid4

import pytest

from app.api.controllers import websocket as websocket_controller
from app.api.controllers.websocket import _extract_access_token


def test_websocket_prefers_bearer_authorization_header() -> None:
    token = _extract_access_token("Bearer header-token", "query-token")

    assert token == "header-token"


def test_websocket_accepts_legacy_query_token() -> None:
    token = _extract_access_token(None, "query-token")

    assert token == "query-token"


def test_websocket_rejects_malformed_authorization_header() -> None:
    token = _extract_access_token("Basic credentials", "query-token")

    assert token is None


@pytest.mark.parametrize(
    ("path", "headers", "expected_token"),
    [
        ("/ws", {"Authorization": "Bearer header-token"}, "header-token"),
        ("/ws?token=query-token", {}, "query-token"),
    ],
)
def test_websocket_authenticates_and_answers_ping(
    app,
    client,
    monkeypatch,
    path: str,
    headers: dict[str, str],
    expected_token: str,
) -> None:
    user_id = uuid4()
    decoded_tokens = []

    class FakeDatabase:
        def close(self) -> None:
            pass

    class FakeUserRepository:
        def __init__(self, _db) -> None:
            pass

        def get(self, requested_user_id):
            assert requested_user_id == user_id
            return SimpleNamespace(id=user_id)

    def decode_token(token: str):
        decoded_tokens.append(token)
        return user_id

    monkeypatch.setattr(websocket_controller, "SessionLocal", FakeDatabase)
    monkeypatch.setattr(websocket_controller, "UserRepository", FakeUserRepository)
    monkeypatch.setattr(websocket_controller, "decode_access_token", decode_token)

    with client.websocket_connect(path, headers=headers) as websocket:
        websocket.send_json({"type": "ping"})
        assert websocket.receive_json() == {"type": "pong"}

    assert decoded_tokens == [expected_token]
