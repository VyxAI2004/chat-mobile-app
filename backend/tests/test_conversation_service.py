from datetime import datetime, timezone
from types import SimpleNamespace
from uuid import uuid4

from app.repositories.conversation import ConversationSummary
from app.schemas.dto.conversation import CreateConversationRequest
from app.schemas.dto.message import MarkReadRequest
from app.services.conversation import ConversationService
from app.shared.enums import ConversationType


class _FakeUnitOfWork:
    def __init__(self, target, current_user_id, peer_user_id):
        self.conversations = SimpleNamespace(
            get_for_user=lambda conversation_id, user_id: object()
        )
        self.messages = SimpleNamespace(get=lambda message_id: target)
        self.message_receipts = _FakeReceipts()
        self.conversation_members = SimpleNamespace(
            list_by_conversation=lambda _: [
                SimpleNamespace(user_id=current_user_id),
                SimpleNamespace(user_id=peer_user_id),
            ]
        )

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        return False


class _FakeReceipts:
    def __init__(self):
        self.read_through_arguments = None
        self.receipt = None

    def mark_read(self, message_id, user_id, read_at):
        self.receipt = SimpleNamespace(
            message_id=message_id,
            user_id=user_id,
            delivered_at=read_at,
            read_at=read_at,
        )
        return self.receipt

    def mark_read_through(self, **kwargs):
        self.read_through_arguments = kwargs

    def get_receipt(self, message_id, user_id):
        return self.receipt


def test_mark_read_uses_target_message_as_composite_boundary() -> None:
    current_user_id = uuid4()
    peer_user_id = uuid4()
    conversation_id = uuid4()
    target_id = uuid4()
    target = SimpleNamespace(
        id=target_id,
        conversation_id=conversation_id,
        server_time_ms=1_700_000_000_000,
    )
    uow = _FakeUnitOfWork(target, current_user_id, peer_user_id)
    service = ConversationService(uow)

    response, other_member_ids = service.mark_read(
        current_user_id,
        conversation_id,
        MarkReadRequest(last_read_message_id=target_id),
    )

    assert response.message_id == target_id
    assert other_member_ids == [peer_user_id]
    assert uow.message_receipts.read_through_arguments == {
        "conversation_id": conversation_id,
        "user_id": current_user_id,
        "server_time_ms": target.server_time_ms,
        "message_id": target_id,
        "read_at": uow.message_receipts.receipt.read_at,
    }


def test_direct_creation_locks_users_before_checking_for_existing_chat() -> None:
    current_user_id = uuid4()
    peer_user_id = uuid4()
    conversation_id = uuid4()
    events = []
    now = datetime.now(timezone.utc)

    class Users:
        def get(self, user_id):
            return object()

        def lock_by_ids(self, user_ids):
            events.append(("lock", user_ids))

    class Conversations:
        def get_direct_conversation(self, first_user_id, second_user_id):
            events.append(("find", first_user_id, second_user_id))
            return None

        def create(self, values):
            events.append(("create", values))
            return SimpleNamespace(
                id=conversation_id,
                type=ConversationType.DIRECT,
                title=None,
                created_by=current_user_id,
                created_at=now,
            )

    class Members:
        def create(self, values):
            events.append(("member", values))

    class UnitOfWork:
        users = Users()
        conversations = Conversations()
        conversation_members = Members()

        def __enter__(self):
            return self

        def __exit__(self, exc_type, exc_value, traceback):
            return False

    service = ConversationService(UnitOfWork())

    response, created = service.create_conversation(
        current_user_id,
        CreateConversationRequest(
            type=ConversationType.DIRECT,
            peer_user_id=peer_user_id,
        ),
    )

    assert response.id == conversation_id
    assert created is True
    assert events[0] == ("lock", [current_user_id, peer_user_id])
    assert events[1] == ("find", current_user_id, peer_user_id)


def test_list_conversations_includes_direct_peer_details() -> None:
    current_user_id = uuid4()
    peer_user_id = uuid4()
    conversation_id = uuid4()
    now = datetime.now(timezone.utc)
    conversation = SimpleNamespace(
        id=conversation_id,
        type=ConversationType.DIRECT,
        title=None,
        created_by=current_user_id,
        created_at=now,
    )
    peer = SimpleNamespace(
        id=peer_user_id,
        display_name="Other User",
        avatar_url=None,
    )

    class UnitOfWork:
        conversations = SimpleNamespace(
            list_for_user=lambda user_id: [
                ConversationSummary(
                    conversation=conversation,
                    last_message=None,
                    unread_count=0,
                    peer_user=peer,
                )
            ]
        )

        def __enter__(self):
            return self

        def __exit__(self, exc_type, exc_value, traceback):
            return False

    response = ConversationService(UnitOfWork()).list_conversations(
        current_user_id
    )

    assert response[0].peer_user is not None
    assert response[0].peer_user.id == peer_user_id
    assert response[0].peer_user.display_name == "Other User"
