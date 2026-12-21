from __future__ import annotations

import asyncio
from uuid import UUID

from fastapi import WebSocket


class ConnectionManager:
    def __init__(self) -> None:
        self._connections: dict[UUID, set[WebSocket]] = {}
        self._loop: asyncio.AbstractEventLoop | None = None

    async def connect(self, user_id: UUID, websocket: WebSocket) -> None:
        self._loop = asyncio.get_running_loop()
        await websocket.accept()
        self._connections.setdefault(user_id, set()).add(websocket)

    def disconnect(self, user_id: UUID, websocket: WebSocket) -> None:
        sockets = self._connections.get(user_id)
        if sockets is None:
            return
        sockets.discard(websocket)
        if not sockets:
            del self._connections[user_id]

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
