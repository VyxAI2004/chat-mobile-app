from datetime import datetime, timezone
from types import SimpleNamespace
from uuid import uuid4

from app.api.controllers import conversations
from app.schemas.dto.message import MarkReadRequest, MarkReadResponse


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
