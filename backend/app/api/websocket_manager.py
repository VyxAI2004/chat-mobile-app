from __future__ import annotations

import asyncio
from dataclasses import dataclass
from uuid import UUID

from fastapi import WebSocket


@dataclass
class ActiveCall:
    call_id: str
    conversation_id: str
    caller_id: UUID
    callee_id: UUID
    accepted: bool = False


class ConnectionManager:
    def __init__(self) -> None:
        self._connections: dict[UUID, set[WebSocket]] = {}
        self._loop: asyncio.AbstractEventLoop | None = None
        self._active_calls: dict[str, ActiveCall] = {}
        self._user_call: dict[UUID, str] = {}

    async def connect(self, user_id: UUID, websocket: WebSocket) -> None:
        self._loop = asyncio.get_running_loop()
        await websocket.accept()
        self._connections.setdefault(user_id, set()).add(websocket)

    def disconnect(self, user_id: UUID, websocket: WebSocket) -> list[tuple[str, UUID]]:
        sockets = self._connections.get(user_id)
        if sockets is not None:
            sockets.discard(websocket)
            if not sockets:
                del self._connections[user_id]
        if user_id in self._connections:
            return []
        call_id = self._user_call.get(user_id)
        if call_id is None:
            return []
        call, peer_id = self.end_call(call_id, user_id)
        if call is not None and peer_id is not None:
            return [(call.call_id, peer_id)]
        return []

    def is_user_online(self, user_id: UUID) -> bool:
        return bool(self._connections.get(user_id))

    def start_call(
        self,
        call_id: str,
        conversation_id: str,
        caller_id: UUID,
        callee_id: UUID,
    ) -> tuple[bool, str | None]:
        if caller_id == callee_id:
            return False, "invalid"
        if caller_id in self._user_call or callee_id in self._user_call:
            return False, "busy"
        call = ActiveCall(
            call_id=call_id,
            conversation_id=conversation_id,
            caller_id=caller_id,
            callee_id=callee_id,
        )
        self._active_calls[call_id] = call
        self._user_call[caller_id] = call_id
        self._user_call[callee_id] = call_id
        return True, None

    def accept_call(self, call_id: str, user_id: UUID) -> ActiveCall | None:
        call = self._active_calls.get(call_id)
        if call is None or call.callee_id != user_id:
            return None
        call.accepted = True
        return call

    def end_call(
        self, call_id: str, user_id: UUID
    ) -> tuple[ActiveCall | None, UUID | None]:
        call = self._active_calls.get(call_id)
        if call is None or user_id not in (call.caller_id, call.callee_id):
            return None, None
        self._active_calls.pop(call_id, None)
        if self._user_call.get(call.caller_id) == call_id:
            self._user_call.pop(call.caller_id, None)
        if self._user_call.get(call.callee_id) == call_id:
            self._user_call.pop(call.callee_id, None)
        peer_id = call.callee_id if user_id == call.caller_id else call.caller_id
        return call, peer_id

    def get_audio_peer(self, call_id: str, sender_id: UUID) -> UUID | None:
        call = self._active_calls.get(call_id)
        if call is None or not call.accepted:
            return None
        if sender_id == call.caller_id:
            return call.callee_id
        if sender_id == call.callee_id:
            return call.caller_id
        return None

    async def send_to_user(self, user_id: UUID, payload: dict) -> None:
        for websocket in list(self._connections.get(user_id, set())):
            try:
                await websocket.send_json(payload)
            except Exception:
                self.disconnect(user_id, websocket)

    async def broadcast_to_users(
        self, user_ids: list[UUID], payload: dict
    ) -> None:
        for user_id in user_ids:
            await self.send_to_user(user_id, payload)

    def broadcast_sync(self, user_ids: list[UUID], payload: dict) -> None:
        if self._loop is None or not user_ids or not self._loop.is_running():
            return
        try:
            asyncio.run_coroutine_threadsafe(
                self.broadcast_to_users(user_ids, payload), self._loop
            )
        except RuntimeError:
            return


connection_manager = ConnectionManager()
