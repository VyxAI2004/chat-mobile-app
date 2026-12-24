from contextlib import nullcontext
from datetime import datetime, timezone
from types import SimpleNamespace
from uuid import uuid4

import pytest
from fastapi import HTTPException
from sqlalchemy.exc import IntegrityError

from app.schemas.dto.message import CreateMessageRequest
from app.services.message import MessageService
from app.shared.enums import ConversationType


def _message(client_id, conversation_id, sender_id):
    return SimpleNamespace(
        id=uuid4(),
        client_id=str(client_id),
        conversation_id=conversation_id,
        sender_id=sender_id,
        type="TEXT",
        text="hello",
        media_url=None,
        file_name=None,
        mime_type=None,
        duration_ms=None,
        latitude=None,
        longitude=None,
        server_time_ms=1_700_000_000_000,
        created_at=datetime.now(timezone.utc),
        metadata_={},
        recalled=False,
    )


class _FakeMessages:
    def __init__(
        self,
        existing=None,
        insert_error=None,
        history=None,
        latest_message=None,
    ):
        self.existing = existing
        self.insert_error = insert_error
        self.history = history or []
        self.latest_message = latest_message
        self.lookup_count = 0
        self.create_count = 0

    def get_by_client_id(self, client_id):
        self.lookup_count += 1
        return self.existing

    def create(self, values):
        self.create_count += 1
        if self.insert_error is not None:
            raise self.insert_error
        return SimpleNamespace(**values, id=uuid4(), created_at=datetime.now(timezone.utc))

    def list_before(self, conversation_id, *, before_ms, before_id, limit):
        self.list_arguments = (conversation_id, before_ms, before_id, limit)
        return self.history

    def get(self, message_id):
        if self.existing is not None and self.existing.id == message_id:
            return self.existing
        return None

    def get_latest(self, conversation_id):
        return self.latest_message


class _FakeUnitOfWork:
    def __init__(
        self,
        messages,
        read_message_ids=None,
        conversation_type=ConversationType.DIRECT,
    ):
        self.messages = messages
        self.conversations = SimpleNamespace(
            get_for_user=lambda conversation_id, user_id: SimpleNamespace(
                type=conversation_type
            )
        )
        self.conversation_members = SimpleNamespace(list_by_conversation=lambda _: [])
        self.receipt = None
        self.message_receipts = SimpleNamespace(
            create=lambda values: None,
            list_read_message_ids_for_other_users=lambda message_ids, user_id: (
                read_message_ids or set()
            ),
            mark_read=self._mark_read,
            mark_read_through=lambda **kwargs: None,
            get_receipt=lambda message_id, user_id: self.receipt,
        )
        self.db = SimpleNamespace(
            begin_nested=lambda: nullcontext(),
            flush=lambda: None,
        )

    def _mark_read(self, message_id, user_id, read_at):
        self.receipt = SimpleNamespace(
            message_id=message_id,
            user_id=user_id,
            delivered_at=read_at,
            read_at=read_at,
        )
        return self.receipt

    def __enter__(self):
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        return False


def test_duplicate_client_id_returns_existing_message_without_insert() -> None:
    client_id = uuid4()
    conversation_id = uuid4()
    sender_id = uuid4()
    existing = _message(client_id, conversation_id, sender_id)
    messages = _FakeMessages(existing=existing)
    service = MessageService(_FakeUnitOfWork(messages))

    response, created, recipients, read_receipt = service.send_message(
        sender_id,
        conversation_id,
        CreateMessageRequest(client_id=client_id, text="hello"),
    )

    assert response.id == existing.id
    assert created is False
    assert recipients == []
    assert read_receipt is None
    assert messages.create_count == 0


def test_duplicate_client_id_used_by_another_sender_returns_conflict() -> None:
    client_id = uuid4()
    conversation_id = uuid4()
    existing = _message(client_id, conversation_id, uuid4())
    service = MessageService(
        _FakeUnitOfWork(_FakeMessages(existing=existing))
    )

    with pytest.raises(HTTPException) as error:
        service.send_message(
            uuid4(),
            conversation_id,
            CreateMessageRequest(client_id=client_id, text="hello"),
        )

    assert error.value.status_code == 409


def test_concurrent_duplicate_insert_returns_existing_message() -> None:
    client_id = uuid4()
    conversation_id = uuid4()
    sender_id = uuid4()
    existing = _message(client_id, conversation_id, sender_id)
    messages = _FakeMessages(
        insert_error=IntegrityError("insert", {}, RuntimeError("duplicate"))
    )
    messages.get_by_client_id = lambda _: (
        None if messages.lookup_count == 1 else existing
    )
    original_lookup = messages.get_by_client_id

    def lookup(client_id):
        messages.lookup_count += 1
        return original_lookup(client_id)

    messages.get_by_client_id = lookup
    service = MessageService(_FakeUnitOfWork(messages))

    response, created, recipients, read_receipt = service.send_message(
        sender_id,
        conversation_id,
        CreateMessageRequest(client_id=client_id, text="hello"),
    )

    assert response.id == existing.id
    assert created is False
    assert recipients == []
    assert read_receipt is None
    assert messages.create_count == 1


def test_history_service_forwards_composite_cursor() -> None:
    conversation_id = uuid4()
    current_user_id = uuid4()
    before_id = uuid4()
    messages = _FakeMessages()
    service = MessageService(_FakeUnitOfWork(messages))

    result = service.list_messages(
        current_user_id,
        conversation_id,
        before_ms=1_700_000_000_000,
        before_id=before_id,
        limit=17,
    )

    assert result == []
    assert messages.list_arguments == (
        conversation_id,
        1_700_000_000_000,
        before_id,
        17,
    )


def test_history_includes_peer_read_status_for_own_messages() -> None:
    conversation_id = uuid4()
    current_user_id = uuid4()
    own_message = _message(uuid4(), conversation_id, current_user_id)
    peer_message = _message(uuid4(), conversation_id, uuid4())
    messages = _FakeMessages(history=[own_message, peer_message])
    service = MessageService(
        _FakeUnitOfWork(messages, read_message_ids={own_message.id})
    )

    result = service.list_messages(current_user_id, conversation_id)

    assert result[0].read_by_peer is True
    assert result[1].read_by_peer is False


def test_sending_direct_reply_marks_previous_peer_message_read() -> None:
    conversation_id = uuid4()
    current_user_id = uuid4()
    previous_message = _message(uuid4(), conversation_id, uuid4())
    messages = _FakeMessages(latest_message=previous_message)
    uow = _FakeUnitOfWork(messages)
    service = MessageService(uow)

    _, created, _, read_receipt = service.send_message(
        current_user_id,
        conversation_id,
        CreateMessageRequest(client_id=uuid4(), text="reply"),
    )

    assert created is True
    assert read_receipt is not None
    assert read_receipt.message_id == previous_message.id
    assert read_receipt.user_id == current_user_id
    assert uow.receipt.message_id == previous_message.id


def test_sending_group_reply_does_not_mark_messages_read() -> None:
    conversation_id = uuid4()
    current_user_id = uuid4()
    previous_message = _message(uuid4(), conversation_id, uuid4())
    messages = _FakeMessages(latest_message=previous_message)
    uow = _FakeUnitOfWork(messages, conversation_type=ConversationType.GROUP)
    service = MessageService(uow)

    _, created, _, read_receipt = service.send_message(
        current_user_id,
        conversation_id,
        CreateMessageRequest(client_id=uuid4(), text="reply"),
    )

    assert created is True
    assert read_receipt is None
    assert uow.receipt is None


def test_recall_message_clears_content_and_notifies_other_members() -> None:
    conversation_id = uuid4()
    sender_id = uuid4()
    peer_id = uuid4()
    existing = _message(uuid4(), conversation_id, sender_id)
    existing.text = "secret message"
    existing.media_url = "/api/media/photo.png"
    messages = _FakeMessages(existing=existing)
    uow = _FakeUnitOfWork(messages)
    uow.conversation_members = SimpleNamespace(
        list_by_conversation=lambda _: [
            SimpleNamespace(user_id=sender_id),
            SimpleNamespace(user_id=peer_id),
        ]
    )
    service = MessageService(uow)

    response, recipient_ids = service.recall_message(
        sender_id, conversation_id, existing.id
    )

    assert existing.text is None
    assert existing.media_url is None
    assert existing.metadata_["recalled"] is True
    assert response.text is None
    assert recipient_ids == [peer_id]


def test_recall_message_rejects_non_sender_with_403() -> None:
    conversation_id = uuid4()
    sender_id = uuid4()
    other_user_id = uuid4()
    existing = _message(uuid4(), conversation_id, sender_id)
    service = MessageService(_FakeUnitOfWork(_FakeMessages(existing=existing)))

    with pytest.raises(HTTPException) as error:
        service.recall_message(other_user_id, conversation_id, existing.id)

    assert error.value.status_code == 403


def test_recall_message_returns_404_when_missing() -> None:
    service = MessageService(_FakeUnitOfWork(_FakeMessages()))

    with pytest.raises(HTTPException) as error:
        service.recall_message(uuid4(), uuid4(), uuid4())

    assert error.value.status_code == 404
