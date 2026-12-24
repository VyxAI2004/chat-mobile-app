from __future__ import annotations

from uuid import UUID

from fastapi import APIRouter, HTTPException, Query, Response, status
from fastapi.responses import JSONResponse

from app.api.dependencies.security import CurrentUser
from app.api.dependencies.services import (
    ConversationServiceDep,
    MessageServiceDep,
)
from app.api.websocket_manager import connection_manager
from app.schemas.dto.conversation import (
    AddConversationMembersRequest,
    ConversationListItemResponse,
    ConversationMemberResponse,
    ConversationResponse,
    CreateConversationRequest,
)
from app.schemas.dto.message import (
    CreateMessageRequest,
    MarkReadRequest,
    MarkReadResponse,
    MessageResponse,
)

router = APIRouter(prefix="/conversations", tags=["conversations"])


@router.get("", response_model=list[ConversationListItemResponse])
def list_conversations(
    current_user: CurrentUser, service: ConversationServiceDep
) -> list[ConversationListItemResponse]:
    return service.list_conversations(current_user.id)


@router.post("", response_model=ConversationResponse, status_code=201)
def create_conversation(
    payload: CreateConversationRequest,
    current_user: CurrentUser,
    service: ConversationServiceDep,
) -> JSONResponse:
    response, created = service.create_conversation(current_user.id, payload)
    return JSONResponse(
        status_code=201 if created else 200,
        content=response.model_dump(mode="json"),
    )


@router.get(
    "/{conversation_id}/messages", response_model=list[MessageResponse]
)
def list_messages(
    conversation_id: UUID,
    current_user: CurrentUser,
    service: MessageServiceDep,
    before: int | None = Query(default=None),
    before_id: UUID | None = Query(default=None),
    limit: int = Query(default=50, ge=1, le=100),
) -> list[MessageResponse]:
    if before_id is not None and before is None:
        raise HTTPException(
            status_code=status.HTTP_422_UNPROCESSABLE_CONTENT,
            detail="before is required when before_id is provided",
        )
    return service.list_messages(
        current_user.id,
        conversation_id,
        before_ms=before,
        before_id=before_id,
        limit=limit,
    )


@router.post(
    "/{conversation_id}/messages",
    response_model=MessageResponse,
    status_code=201,
)
def send_message(
    conversation_id: UUID,
    payload: CreateMessageRequest,
    current_user: CurrentUser,
    service: MessageServiceDep,
) -> JSONResponse:
    response, created, recipient_ids, read_receipt = service.send_message(
        current_user.id, conversation_id, payload
    )
    if created:
        connection_manager.broadcast_sync(
            recipient_ids,
            {
                "type": "message.created",
                "message": response.model_dump(mode="json"),
            },
        )
        if read_receipt is not None:
            connection_manager.broadcast_sync(
                recipient_ids,
                {
                    "type": "receipt.updated",
                    "conversation_id": str(conversation_id),
                    "user_id": str(current_user.id),
                    "message_id": str(read_receipt.message_id),
                    "read_at": int(read_receipt.read_at.timestamp() * 1000)
                    if read_receipt.read_at
                    else None,
                },
            )
    return JSONResponse(
        status_code=201 if created else 200,
        content=response.model_dump(mode="json"),
    )


@router.post(
    "/{conversation_id}/messages/{message_id}/recall",
    response_model=MessageResponse,
)
def recall_message(
    conversation_id: UUID,
    message_id: UUID,
    current_user: CurrentUser,
    service: MessageServiceDep,
) -> MessageResponse:
    response, recipient_ids = service.recall_message(
        current_user.id, conversation_id, message_id
    )
    connection_manager.broadcast_sync(
        recipient_ids,
        {
            "type": "message.recalled",
            "message": response.model_dump(mode="json"),
        },
    )
    return response


@router.post("/{conversation_id}/read", response_model=MarkReadResponse)
def mark_read(
    conversation_id: UUID,
    payload: MarkReadRequest,
    current_user: CurrentUser,
    service: ConversationServiceDep,
) -> MarkReadResponse:
    response, other_member_ids = service.mark_read(
        current_user.id, conversation_id, payload
    )
    connection_manager.broadcast_sync(
        other_member_ids,
        {
            "type": "receipt.updated",
            "conversation_id": str(conversation_id),
            "user_id": str(current_user.id),
            "message_id": str(response.message_id),
            "read_at": int(response.read_at.timestamp() * 1000)
            if response.read_at
            else None,
        },
    )
    return response


@router.get(
    "/{conversation_id}/members",
    response_model=list[ConversationMemberResponse],
)
def list_conversation_members(
    conversation_id: UUID,
    current_user: CurrentUser,
    service: ConversationServiceDep,
) -> list[ConversationMemberResponse]:
    return service.list_members(current_user.id, conversation_id)


@router.post(
    "/{conversation_id}/members",
    response_model=list[ConversationMemberResponse],
)
def add_conversation_members(
    conversation_id: UUID,
    payload: AddConversationMembersRequest,
    current_user: CurrentUser,
    service: ConversationServiceDep,
) -> list[ConversationMemberResponse]:
    return service.add_members(current_user.id, conversation_id, payload)


@router.delete(
    "/{conversation_id}/members/{member_user_id}",
    status_code=status.HTTP_204_NO_CONTENT,
)
def remove_conversation_member(
    conversation_id: UUID,
    member_user_id: UUID,
    current_user: CurrentUser,
    service: ConversationServiceDep,
) -> Response:
    service.remove_member(current_user.id, conversation_id, member_user_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)


@router.delete(
    "/{conversation_id}",
    status_code=status.HTTP_204_NO_CONTENT,
)
def delete_conversation(
    conversation_id: UUID,
    current_user: CurrentUser,
    service: ConversationServiceDep,
) -> Response:
    service.delete_conversation(current_user.id, conversation_id)
    return Response(status_code=status.HTTP_204_NO_CONTENT)
