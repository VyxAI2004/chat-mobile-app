from datetime import datetime, timezone
from types import SimpleNamespace
from uuid import uuid4

import pytest
from fastapi import HTTPException

from app.repositories.conversation import ConversationSummary
from app.schemas.dto.conversation import (
    AddConversationMembersRequest,
    CreateConversationRequest,
)
from app.schemas.dto.message import MarkReadRequest
from app.services.conversation import ConversationService
from app.shared.enums import ConversationMemberRole, ConversationType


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


def test_group_members_list_add_and_remove() -> None:
    owner_id = uuid4()
    member_id = uuid4()
    new_member_id = uuid4()
    conversation_id = uuid4()
    now = datetime.now(timezone.utc)

    users_by_id = {
        owner_id: SimpleNamespace(
            id=owner_id, phone="0901000001", display_name="Owner", avatar_url=None
        ),
        member_id: SimpleNamespace(
            id=member_id, phone="0901000002", display_name="Member", avatar_url=None
        ),
        new_member_id: SimpleNamespace(
            id=new_member_id, phone="0901000003", display_name="Newbie", avatar_url=None
        ),
    }
    members_map = {
        owner_id: SimpleNamespace(
            conversation_id=conversation_id,
            user_id=owner_id,
            role=ConversationMemberRole.OWNER,
            joined_at=now,
            user=users_by_id[owner_id],
        ),
        member_id: SimpleNamespace(
            conversation_id=conversation_id,
            user_id=member_id,
            role=ConversationMemberRole.MEMBER,
            joined_at=now,
            user=users_by_id[member_id],
        ),
    }

    class Users:
        def get_multi(self, *, filters=None, limit=100):
            ids = (filters or {}).get("id__in", [])
            return [users_by_id[uid] for uid in ids if uid in users_by_id]

    class Members:
        def list_with_users(self, conv_id):
            return list(members_map.values())

        def is_member(self, conv_id, uid):
            return uid in members_map

        def get_membership(self, conv_id, uid):
            return members_map.get(uid)

        def create(self, values):
            uid = values["user_id"]
            members_map[uid] = SimpleNamespace(
                conversation_id=values["conversation_id"],
                user_id=uid,
                role=values["role"],
                joined_at=now,
                user=users_by_id[uid],
            )
            return members_map[uid]

        def remove_member(self, conv_id, uid):
            return members_map.pop(uid, None) is not None

    group_conversation = SimpleNamespace(
        id=conversation_id,
        type=ConversationType.GROUP,
        title="Study Group",
        created_by=owner_id,
        created_at=now,
    )

    class UnitOfWork:
        users = Users()
        conversations = SimpleNamespace(
            get_for_user=lambda conv_id, uid: (
                group_conversation if uid in members_map else None
            )
        )
        conversation_members = Members()

        def __enter__(self):
            return self

        def __exit__(self, exc_type, exc_value, traceback):
            return False

    service = ConversationService(UnitOfWork())

    listed = service.list_members(owner_id, conversation_id)
    assert [m.user_id for m in listed] == [owner_id, member_id]

    added = service.add_members(
        owner_id,
        conversation_id,
        AddConversationMembersRequest(member_ids=[member_id, new_member_id]),
    )
    assert [m.user_id for m in added] == [owner_id, member_id, new_member_id]

    with pytest.raises(HTTPException) as forbidden_exc:
        service.remove_member(member_id, conversation_id, new_member_id)
    assert forbidden_exc.value.status_code == 403

    with pytest.raises(HTTPException) as owner_exc:
        service.remove_member(owner_id, conversation_id, owner_id)
    assert owner_exc.value.status_code == 400

    service.remove_member(owner_id, conversation_id, new_member_id)
    assert new_member_id not in members_map

    service.remove_member(member_id, conversation_id, member_id)
    assert member_id not in members_map


def test_delete_group_conversation_by_owner_and_member() -> None:
    owner_id = uuid4()
    member_id = uuid4()
    conversation_id = uuid4()
    now = datetime.now(timezone.utc)
    deleted_ids: list = []
    members_map = {
        owner_id: SimpleNamespace(
            conversation_id=conversation_id,
            user_id=owner_id,
            role=ConversationMemberRole.OWNER,
            joined_at=now,
        ),
        member_id: SimpleNamespace(
            conversation_id=conversation_id,
            user_id=member_id,
            role=ConversationMemberRole.MEMBER,
            joined_at=now,
        ),
    }
    group_conversation = SimpleNamespace(
        id=conversation_id,
        type=ConversationType.GROUP,
        title="Team",
        created_by=owner_id,
        created_at=now,
    )

    class UnitOfWork:
        conversations = SimpleNamespace(
            get_for_user=lambda conv_id, uid: (
                group_conversation if uid in members_map else None
            ),
            hard_delete=lambda conv_id: deleted_ids.append(conv_id) or True,
        )
        conversation_members = SimpleNamespace(
            get_membership=lambda conv_id, uid: members_map.get(uid),
            remove_member=lambda conv_id, uid: members_map.pop(uid, None) is not None,
        )

        def __enter__(self):
            return self

        def __exit__(self, exc_type, exc_value, traceback):
            return False

    service = ConversationService(UnitOfWork())

    service.delete_conversation(member_id, conversation_id)
    assert member_id not in members_map
    assert deleted_ids == []

    service.delete_conversation(owner_id, conversation_id)
    assert deleted_ids == [conversation_id]
