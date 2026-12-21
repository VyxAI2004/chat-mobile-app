from __future__ import annotations

from fastapi import APIRouter

from app.api.dependencies.services import AuthServiceDep
from app.schemas.dto.auth import AuthResponse, LoginRequest, RegisterRequest

router = APIRouter(prefix="/auth", tags=["auth"])


@router.post("/register", response_model=AuthResponse, status_code=201)
def register(payload: RegisterRequest, service: AuthServiceDep) -> AuthResponse:
    return service.register(payload)


@router.post("/login", response_model=AuthResponse)
def login(payload: LoginRequest, service: AuthServiceDep) -> AuthResponse:
    return service.login(payload)
