from datetime import datetime, timezone
from types import SimpleNamespace
from uuid import UUID, uuid4

from fastapi import HTTPException

from app.api.dependencies.security import get_current_user
from app.api.dependencies.services import (
    get_auth_service,
    get_conversation_service,
    get_media_service,
    get_message_service,
    get_user_service,
)
from app.config.settings import settings
from app.schemas.dto.auth import AuthResponse
from app.schemas.dto.conversation import ConversationResponse
from app.schemas.dto.message import MessageResponse
from app.schemas.dto.user import UserResponse
from app.shared.enums import ConversationType, MessageType

NOW = datetime(2026, 1, 1, tzinfo=timezone.utc)
USER_ID = UUID("aaaaaaaa-aaaa-4aaa-8aaa-aaaaaaaaaaaa")


def _user_response(user_id: UUID = USER_ID) -> UserResponse:
    return UserResponse(
        id=user_id,
        phone="+84901234567",
        display_name="Test User",
        created_at=NOW,
    )


def _message_response(
    conversation_id: UUID, stored_name: str | None = None
) -> MessageResponse:
    return MessageResponse(
        id=uuid4(),
        client_id=str(uuid4()),
        conversation_id=conversation_id,
        sender_id=USER_ID,
        type=MessageType.IMAGE if stored_name else MessageType.TEXT,
        text=None if stored_name else "hello",
        media_url=f"media/{stored_name}" if stored_name else None,
        server_time_ms=1_700_000_000_000,
        created_at=NOW,
    )


def test_auth_routes_return_expected_status_codes(app, client) -> None:
    class AuthService:
        def register(self, payload):
            return AuthResponse(
                access_token="test-token",
                user=_user_response(),
            )

        def login(self, payload):
            if payload.password == "wrong-password":
                raise HTTPException(
                    status_code=401,
                    detail="Invalid phone or password",
                )
            return AuthResponse(
                access_token="test-token",
                user=_user_response(),
            )

    app.dependency_overrides[get_auth_service] = lambda: AuthService()

    register = client.post(
        "/api/auth/register",
        json={
            "phone": "+84901234567",
            "password": "valid-password",
            "display_name": "Test User",
        },
    )
    login = client.post(
        "/api/auth/login",
        json={"phone": "+84901234567", "password": "valid-password"},
    )
    invalid_login = client.post(
        "/api/auth/login",
        json={"phone": "+84901234567", "password": "wrong-password"},
    )

    assert register.status_code == 201
    assert register.json()["token_type"] == "bearer"
    assert login.status_code == 200
    assert invalid_login.status_code == 401


def test_openapi_uses_http_bearer_authorization(client) -> None:
    openapi = client.get("/openapi.json").json()

    bearer_scheme = openapi["components"]["securitySchemes"]["HTTPBearer"]
    conversation_security = openapi["paths"]["/api/conversations"]["get"]["security"]

    assert bearer_scheme == {"type": "http", "scheme": "bearer"}
    assert {"HTTPBearer": []} in conversation_security


def test_missing_bearer_token_remains_unauthorized(client) -> None:
    response = client.get("/api/conversations")

    assert response.status_code == 401
    assert response.headers["www-authenticate"] == "Bearer"


def test_user_search_forwards_phone_and_name_query(app, client) -> None:
    current_user_id = uuid4()

    class UserService:
        search_arguments = None

        def search_users(self, user_id, *, phone, q, limit):
            self.search_arguments = (user_id, phone, q, limit)
            return [_user_response(uuid4())]

    service = UserService()
    app.dependency_overrides[get_current_user] = lambda: SimpleNamespace(
        id=current_user_id
    )
    app.dependency_overrides[get_user_service] = lambda: service

    response = client.get(
        "/api/users/search",
        params={"phone": "+8490", "q": "Test", "limit": 7},
    )

    assert response.status_code == 200
    assert len(response.json()) == 1
    assert service.search_arguments == (current_user_id, "+8490", "Test", 7)


def test_direct_and_group_conversations_can_be_created(app, client) -> None:
    current_user_id = uuid4()
    created_requests = []

    class ConversationService:
        def create_conversation(self, user_id, payload):
            created_requests.append((user_id, payload))
            return (
                ConversationResponse(
                    id=uuid4(),
                    type=payload.type,
                    title=payload.title,
                    created_by=user_id,
                    created_at=NOW,
                ),
                True,
            )

    app.dependency_overrides[get_current_user] = lambda: SimpleNamespace(
        id=current_user_id
    )
    app.dependency_overrides[get_conversation_service] = (
        lambda: ConversationService()
    )
    peer_id = uuid4()

    direct = client.post(
        "/api/conversations",
        json={"type": "DIRECT", "peer_user_id": str(peer_id)},
    )
    group = client.post(
        "/api/conversations",
        json={
            "type": "GROUP",
            "title": "Project",
            "member_ids": [str(peer_id)],
        },
    )

    assert direct.status_code == 201
    assert direct.json()["type"] == ConversationType.DIRECT.value
    assert group.status_code == 201
    assert group.json()["type"] == ConversationType.GROUP.value
    assert len(created_requests) == 2


def test_history_request_forwards_composite_cursor(app, client) -> None:
    conversation_id = uuid4()
    before_id = uuid4()

    class MessageService:
        arguments = None

        def list_messages(
            self, user_id, requested_conversation_id, *, before_ms, before_id, limit
        ):
            self.arguments = (
                user_id,
                requested_conversation_id,
                before_ms,
                before_id,
                limit,
            )
            return []

    service = MessageService()
    app.dependency_overrides[get_current_user] = lambda: SimpleNamespace(
        id=USER_ID
    )
    app.dependency_overrides[get_message_service] = lambda: service

    response = client.get(
        f"/api/conversations/{conversation_id}/messages",
        params={
            "before": 1_700_000_000_000,
            "before_id": str(before_id),
            "limit": 17,
        },
    )

    assert response.status_code == 200
    assert response.json() == []
    assert service.arguments == (
        USER_ID,
        conversation_id,
        1_700_000_000_000,
        before_id,
        17,
    )

    invalid_cursor = client.get(
        f"/api/conversations/{conversation_id}/messages",
        params={"before_id": str(before_id)},
    )
    assert invalid_cursor.status_code == 422


def test_duplicate_message_response_uses_http_200(app, client) -> None:
    conversation_id = uuid4()
    existing_message = _message_response(conversation_id)

    class MessageService:
        def send_message(self, user_id, requested_conversation_id, payload):
            return existing_message, False, [], None

    app.dependency_overrides[get_current_user] = lambda: SimpleNamespace(
        id=USER_ID
    )
    app.dependency_overrides[get_message_service] = lambda: MessageService()

    response = client.post(
        f"/api/conversations/{conversation_id}/messages",
        json={"client_id": str(uuid4()), "type": "TEXT", "text": "hello"},
    )

    assert response.status_code == 200
    assert response.json()["id"] == str(existing_message.id)


def test_media_upload_requires_authentication(client) -> None:
    response = client.post(
        "/api/media/upload",
        files={"file": ("image.png", b"\x89PNG\r\n\x1a\n", "image/png")},
    )

    assert response.status_code == 401


def test_media_upload_enforces_limit_before_persisting(
    app, client, monkeypatch, tmp_path
) -> None:
    from app.services.media import MediaService

    monkeypatch.setattr(settings, "MAX_FILE_SIZE_BYTES", 5)
    app.dependency_overrides[get_current_user] = lambda: SimpleNamespace(
        id=USER_ID
    )
    app.dependency_overrides[get_media_service] = lambda: MediaService(tmp_path)

    response = client.post(
        "/api/media/upload",
        files={"file": ("image.png", b"\x89PNG\r\n\x1a\n", "image/png")},
    )

    assert response.status_code == 413
    assert list(tmp_path.iterdir()) == []


def test_media_download_requires_conversation_membership(
    app, client, tmp_path
) -> None:
    conversation_id = uuid4()
    stored_name = f"{uuid4()}.jpg"
    media_path = tmp_path / stored_name
    media_path.write_bytes(b"\xff\xd8\xffdata")

    class MessageService:
        def get_by_media_url(self, media_url):
            return _message_response(conversation_id, stored_name)

    class ConversationService:
        def get_for_user(self, requested_conversation_id, user_id):
            raise HTTPException(status_code=404, detail="Conversation not found")

    app.dependency_overrides[get_current_user] = lambda: SimpleNamespace(
        id=USER_ID
    )
    app.dependency_overrides[get_message_service] = lambda: MessageService()
    app.dependency_overrides[get_conversation_service] = (
        lambda: ConversationService()
    )
    app.dependency_overrides[get_media_service] = lambda: SimpleNamespace(
        upload_dir=tmp_path
    )

    response = client.get(f"/api/media/{stored_name}")

    assert response.status_code == 404


def test_media_download_succeeds_for_conversation_member(
    app, client, tmp_path
) -> None:
    from app.services.media import MediaService

    conversation_id = uuid4()
    stored_name = f"{uuid4()}.jpg"
    content = b"\xff\xd8\xffdata"
    (tmp_path / stored_name).write_bytes(content)

    class MessageService:
        def get_by_media_url(self, media_url):
            return _message_response(conversation_id, stored_name)

    class ConversationService:
        def get_for_user(self, requested_conversation_id, user_id):
            return ConversationResponse(
                id=requested_conversation_id,
                type=ConversationType.DIRECT,
                created_by=USER_ID,
                created_at=NOW,
            )

    app.dependency_overrides[get_current_user] = lambda: SimpleNamespace(
        id=USER_ID
    )
    app.dependency_overrides[get_message_service] = lambda: MessageService()
    app.dependency_overrides[get_conversation_service] = (
        lambda: ConversationService()
    )
    app.dependency_overrides[get_media_service] = lambda: MediaService(tmp_path)

    response = client.get(f"/api/media/{stored_name}")

    assert response.status_code == 200
    assert response.content == content
