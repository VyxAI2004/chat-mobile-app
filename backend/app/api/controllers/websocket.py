from __future__ import annotations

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
    await connection_manager.connect(user_id, websocket)
    try:
        while True:
            payload = await websocket.receive_json()
            if payload.get("type") == "ping":
                await websocket.send_json({"type": "pong"})
    except WebSocketDisconnect:
        connection_manager.disconnect(user_id, websocket)
    except Exception:
        connection_manager.disconnect(user_id, websocket)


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
