from __future__ import annotations

from fastapi import APIRouter, Query, Response, status

from app.api.dependencies.security import CurrentUser
from app.api.dependencies.services import UserServiceDep
from app.schemas.dto.user import (
    ChangePasswordRequest,
    UserResponse,
    UserUpdateRequest,
)

router = APIRouter(prefix="/users", tags=["users"])


@router.get("/me", response_model=UserResponse)
def get_me(current_user: CurrentUser, service: UserServiceDep) -> UserResponse:
    return service.get_me(current_user.id)


@router.patch("/me", response_model=UserResponse)
def update_me(
    payload: UserUpdateRequest,
    current_user: CurrentUser,
    service: UserServiceDep,
) -> UserResponse:
    return service.update_me(current_user.id, payload)


@router.get("/search", response_model=list[UserResponse])
def search_users(
    current_user: CurrentUser,
    service: UserServiceDep,
    phone: str | None = Query(default=None),
    q: str | None = Query(default=None),
    limit: int = Query(default=20, ge=1, le=100),
) -> list[UserResponse]:
    return service.search_users(
        current_user.id, phone=phone, q=q, limit=limit
    )


@router.post("/me/password", status_code=status.HTTP_204_NO_CONTENT)
def change_password(
    payload: ChangePasswordRequest,
    current_user: CurrentUser,
    service: UserServiceDep,
) -> Response:
    service.change_password(current_user.id, payload)
    return Response(status_code=status.HTTP_204_NO_CONTENT)
