from contextlib import nullcontext
from datetime import datetime, timezone
from types import SimpleNamespace
from uuid import uuid4

import pytest
from fastapi import HTTPException
from sqlalchemy.exc import IntegrityError

from app.schemas.dto.message import CreateMessageRequest
from app.services.message import MessageService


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
    )


class _FakeMessages:
    def __init__(self, existing=None, insert_error=None, history=None):
        self.existing = existing
        self.insert_error = insert_error
        self.history = history or []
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


class _FakeUnitOfWork:
    def __init__(self, messages, read_message_ids=None):
        self.messages = messages
        self.conversations = SimpleNamespace(
            get_for_user=lambda conversation_id, user_id: object()
        )
        self.conversation_members = SimpleNamespace(list_by_conversation=lambda _: [])
        self.message_receipts = SimpleNamespace(
            create=lambda values: None,
            list_read_message_ids_for_other_users=lambda message_ids, user_id: (
                read_message_ids or set()
            ),
        )
        self.db = SimpleNamespace(begin_nested=lambda: nullcontext())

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

    response, created, recipients = service.send_message(
        sender_id,
        conversation_id,
        CreateMessageRequest(client_id=client_id, text="hello"),
    )

    assert response.id == existing.id
    assert created is False
    assert recipients == []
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

    response, created, recipients = service.send_message(
        sender_id,
        conversation_id,
        CreateMessageRequest(client_id=client_id, text="hello"),
    )

    assert response.id == existing.id
    assert created is False
    assert recipients == []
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
