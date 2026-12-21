from fastapi import APIRouter

from app.api.controllers import auth, conversations, media, users, websocket

api_router = APIRouter(prefix="/api")

for _router in (
    auth.router,
    users.router,
    conversations.router,
    media.router,
):
    api_router.include_router(_router)

root_router = APIRouter()
root_router.include_router(websocket.router)

__all__ = ["api_router", "root_router"]
