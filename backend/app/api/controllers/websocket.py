from __future__ import annotations

from uuid import UUID

from fastapi import APIRouter, Header, HTTPException, Query, WebSocket
from starlette.websockets import WebSocketDisconnect

from app.api.websocket_manager import connection_manager
from app.core.database import SessionLocal
from app.core.security import decode_access_token
from app.repositories import UserRepository

router = APIRouter(tags=["websocket"])


@router.websocket("/ws")
async def websocket_endpoint(
    websocket: WebSocket,
    token: str | None = Query(default=None),
    authorization: str | None = Header(default=None),
) -> None:
    access_token = _extract_access_token(authorization, token)
    if access_token is None:
        await websocket.accept()
        await websocket.close(code=4401)
        return
    try:
        user_id = decode_access_token(access_token)
    except HTTPException:
        await websocket.accept()
        await websocket.close(code=4401)
        return
    db = SessionLocal()
    try:
        user = UserRepository(db).get(user_id)
    finally:
        db.close()
    if user is None:
        await websocket.accept()
        await websocket.close(code=4401)
        return
    caller_name = getattr(user, "display_name", "") or ""
    caller_avatar_url = getattr(user, "avatar_url", None)
    await connection_manager.connect(user_id, websocket)
    try:
        while True:
            payload = await websocket.receive_json()
            event_type = payload.get("type")
            if event_type == "ping":
                await websocket.send_json({"type": "pong"})
            elif isinstance(event_type, str) and event_type.startswith("call."):
                await _handle_call_event(
                    event_type=event_type,
                    payload=payload,
                    user_id=user_id,
                    user_display_name=caller_name,
                    user_avatar_url=caller_avatar_url,
                )
    except WebSocketDisconnect:
        ended = connection_manager.disconnect(user_id, websocket)
        await _notify_ended_calls(ended)
    except Exception:
        ended = connection_manager.disconnect(user_id, websocket)
        await _notify_ended_calls(ended)


async def _handle_call_event(
    *,
    event_type: str,
    payload: dict,
    user_id: UUID,
    user_display_name: str,
    user_avatar_url: str | None,
) -> None:
    call_id = str(payload.get("call_id") or "").strip()
    if not call_id:
        return

    if event_type == "call.invite":
        raw_target = payload.get("target_user_id")
        conversation_id = str(payload.get("conversation_id") or "").strip()
        try:
            target_user_id = UUID(str(raw_target))
        except (ValueError, TypeError):
            await connection_manager.send_to_user(
                user_id,
                {"type": "call.rejected", "call_id": call_id, "reason": "invalid"},
            )
            return

        started, reason = connection_manager.start_call(
            call_id=call_id,
            conversation_id=conversation_id,
            caller_id=user_id,
            callee_id=target_user_id,
        )
        if not started:
            await connection_manager.send_to_user(
                user_id,
                {"type": "call.rejected", "call_id": call_id, "reason": reason},
            )
            return

        await connection_manager.send_to_user(
            target_user_id,
            {
                "type": "call.invite",
                "call_id": call_id,
                "conversation_id": conversation_id,
                "caller_id": str(user_id),
                "caller_name": user_display_name,
                "caller_avatar_url": user_avatar_url,
            },
        )
        return

    if event_type == "call.accept":
        call = connection_manager.accept_call(call_id, user_id)
        if call is not None:
            await connection_manager.send_to_user(
                call.caller_id,
                {"type": "call.accepted", "call_id": call_id},
            )
        return

    if event_type == "call.reject":
        call, peer_id = connection_manager.end_call(call_id, user_id)
        if call is not None and peer_id is not None:
            await connection_manager.send_to_user(
                peer_id,
                {
                    "type": "call.rejected",
                    "call_id": call_id,
                    "reason": str(payload.get("reason") or "declined"),
                },
            )
        return

    if event_type == "call.end":
        call, peer_id = connection_manager.end_call(call_id, user_id)
        if call is not None and peer_id is not None:
            await connection_manager.send_to_user(
                peer_id,
                {"type": "call.ended", "call_id": call_id, "reason": "ended"},
            )
        return

    if event_type == "call.audio":
        audio_data = payload.get("data")
        if not isinstance(audio_data, str) or not audio_data:
            return
        peer_id = connection_manager.get_audio_peer(call_id, user_id)
        if peer_id is not None:
            await connection_manager.send_to_user(
                peer_id,
                {"type": "call.audio", "call_id": call_id, "data": audio_data},
            )


async def _notify_ended_calls(ended: list[tuple[str, UUID]]) -> None:
    for call_id, peer_id in ended:
        await connection_manager.send_to_user(
            peer_id,
            {"type": "call.ended", "call_id": call_id, "reason": "disconnected"},
        )


def _extract_access_token(
    authorization: str | None,
    query_token: str | None,
) -> str | None:
    if authorization is None:
        return query_token

    scheme, separator, credentials = authorization.partition(" ")
    if separator and scheme.lower() == "bearer" and credentials.strip():
        return credentials.strip()
    return None
