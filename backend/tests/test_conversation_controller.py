from datetime import datetime, timezone
from types import SimpleNamespace
from uuid import uuid4

from app.api.controllers import conversations
from app.schemas.dto.message import (
    MarkReadRequest,
    MarkReadResponse,
    MessageResponse,
)
from app.shared.enums import MessageType


def test_mark_read_broadcast_includes_message_boundary(monkeypatch) -> None:
    current_user_id = uuid4()
    conversation_id = uuid4()
    message_id = uuid4()
    peer_user_id = uuid4()
    read_at = datetime.now(timezone.utc)
    receipt = MarkReadResponse(
        message_id=message_id,
        user_id=current_user_id,
        delivered_at=read_at,
        read_at=read_at,
    )
    service = SimpleNamespace(
        mark_read=lambda *_: (receipt, [peer_user_id])
    )
    broadcasts = []
    monkeypatch.setattr(
        conversations.connection_manager,
        "broadcast_sync",
        lambda recipient_ids, event: broadcasts.append((recipient_ids, event)),
    )

    response = conversations.mark_read(
        conversation_id,
        MarkReadRequest(last_read_message_id=message_id),
        SimpleNamespace(id=current_user_id),
        service,
    )

    assert response == receipt
    assert broadcasts == [
        (
            [peer_user_id],
            {
                "type": "receipt.updated",
                "conversation_id": str(conversation_id),
                "user_id": str(current_user_id),
                "message_id": str(message_id),
                "read_at": int(read_at.timestamp() * 1000),
            },
        )
    ]


def test_sending_reply_broadcasts_its_read_receipt(monkeypatch) -> None:
    current_user_id = uuid4()
    peer_user_id = uuid4()
    conversation_id = uuid4()
    message_id = uuid4()
    previous_message_id = uuid4()
    read_at = datetime.now(timezone.utc)
    sent_message = MessageResponse(
        id=message_id,
        client_id=str(uuid4()),
        conversation_id=conversation_id,
        sender_id=current_user_id,
        type=MessageType.TEXT,
        text="reply",
        server_time_ms=1_700_000_000_001,
        created_at=read_at,
    )
    receipt = MarkReadResponse(
        message_id=previous_message_id,
        user_id=current_user_id,
        delivered_at=read_at,
        read_at=read_at,
    )
    service = SimpleNamespace(
        send_message=lambda *_: (sent_message, True, [peer_user_id], receipt)
    )
    broadcasts = []
    monkeypatch.setattr(
        conversations.connection_manager,
        "broadcast_sync",
        lambda recipient_ids, event: broadcasts.append((recipient_ids, event)),
    )

    response = conversations.send_message(
        conversation_id,
        SimpleNamespace(client_id=uuid4(), type=MessageType.TEXT, text="reply"),
        SimpleNamespace(id=current_user_id),
        service,
    )

    assert response.status_code == 201
    assert broadcasts[0][1]["type"] == "message.created"
    assert broadcasts[1] == (
        [peer_user_id],
        {
            "type": "receipt.updated",
            "conversation_id": str(conversation_id),
            "user_id": str(current_user_id),
            "message_id": str(previous_message_id),
            "read_at": int(read_at.timestamp() * 1000),
        },
    )
