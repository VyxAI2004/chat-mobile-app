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


def test_websocket_voice_call_invite_accept_audio_and_end(
    app,
    client,
    monkeypatch,
) -> None:
    caller_id = uuid4()
    callee_id = uuid4()
    users = {
        caller_id: SimpleNamespace(
            id=caller_id, display_name="Minh Anh", avatar_url="https://example.com/a.jpg"
        ),
        callee_id: SimpleNamespace(
            id=callee_id, display_name="Hoang Nam", avatar_url=None
        ),
    }

    class FakeDatabase:
        def close(self) -> None:
            pass

    class FakeUserRepository:
        def __init__(self, _db) -> None:
            pass

        def get(self, requested_user_id):
            return users.get(requested_user_id)

    def decode_token(token: str):
        return caller_id if token == "caller-token" else callee_id

    monkeypatch.setattr(websocket_controller, "SessionLocal", FakeDatabase)
    monkeypatch.setattr(websocket_controller, "UserRepository", FakeUserRepository)
    monkeypatch.setattr(websocket_controller, "decode_access_token", decode_token)

    call_id = str(uuid4())
    conv_id = str(uuid4())

    with client.websocket_connect(
        "/ws", headers={"Authorization": "Bearer caller-token"}
    ) as caller_ws, client.websocket_connect(
        "/ws", headers={"Authorization": "Bearer callee-token"}
    ) as callee_ws:
        caller_ws.send_json(
            {
                "type": "call.invite",
                "call_id": call_id,
                "conversation_id": conv_id,
                "target_user_id": str(callee_id),
            }
        )
        invite = callee_ws.receive_json()
        assert invite["type"] == "call.invite"
        assert invite["call_id"] == call_id
        assert invite["caller_name"] == "Minh Anh"

        callee_ws.send_json({"type": "call.accept", "call_id": call_id})
        accepted = caller_ws.receive_json()
        assert accepted == {"type": "call.accepted", "call_id": call_id}

        caller_ws.send_json(
            {"type": "call.audio", "call_id": call_id, "data": "AAECAw=="}
        )
        audio = callee_ws.receive_json()
        assert audio == {
            "type": "call.audio",
            "call_id": call_id,
            "data": "AAECAw==",
        }

        callee_ws.send_json({"type": "call.end", "call_id": call_id})
        ended = caller_ws.receive_json()
        assert ended["type"] == "call.ended"
        assert ended["call_id"] == call_id


def test_websocket_voice_call_keeps_ringing_when_callee_offline(
    app,
    client,
    monkeypatch,
) -> None:
    caller_id = uuid4()
    offline_callee_id = uuid4()

    class FakeDatabase:
        def close(self) -> None:
            pass

    class FakeUserRepository:
        def __init__(self, _db) -> None:
            pass

        def get(self, requested_user_id):
            if requested_user_id == caller_id:
                return SimpleNamespace(id=caller_id, display_name="Caller", avatar_url=None)
            return None

    monkeypatch.setattr(websocket_controller, "SessionLocal", FakeDatabase)
    monkeypatch.setattr(websocket_controller, "UserRepository", FakeUserRepository)
    monkeypatch.setattr(websocket_controller, "decode_access_token", lambda _t: caller_id)

    call_id = str(uuid4())
    with client.websocket_connect(
        "/ws", headers={"Authorization": "Bearer caller-token"}
    ) as caller_ws:
        caller_ws.send_json(
            {
                "type": "call.invite",
                "call_id": call_id,
                "conversation_id": str(uuid4()),
                "target_user_id": str(offline_callee_id),
            }
        )
        caller_ws.send_json({"type": "ping"})
        assert caller_ws.receive_json() == {"type": "pong"}
        caller_ws.send_json({"type": "call.end", "call_id": call_id})
