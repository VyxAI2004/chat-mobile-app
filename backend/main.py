import logging
import os
import sys
import time

from app.core.logger import configure_utf8_stdio

configure_utf8_stdio()

# Root logging: without this, app loggers propagate to the lastResort handler
# (WARNING+ only, legacy console encoding) and INFO diagnostics are lost.
# Note: logging.basicConfig(encoding=...) only applies when filename is set, so
# we reconfigure sys.stderr to UTF-8 above and attach a StreamHandler explicitly.
logging.basicConfig(
    level=os.environ.get("LOG_LEVEL", "INFO"),
    format="%(asctime)s %(name)s %(levelname)s %(message)s",
    handlers=[logging.StreamHandler(sys.stderr)],
    force=True,
)

from fastapi import FastAPI, Request
from fastapi.exceptions import ResponseValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from starlette.types import ASGIApp, Receive, Scope, Send

from app_environment import AppEnvironment
from app.api.routes import routers
from app.config.settings import settings

logger = logging.getLogger(__name__)

app = FastAPI(debug=settings.APP_DEBUG)


class ASGIRequestLoggingMiddleware:
    """Pure ASGI Logging Middleware: Thay thế BaseHTTPMiddleware,
    đo lường chính xác tốc độ phản hồi mà không block stream.
    """
    def __init__(self, app: ASGIApp):
        self.app = app

    async def __call__(self, scope: Scope, receive: Receive, send: Send):
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return

        start_perf = time.perf_counter()
        status_code = 500

        async def send_wrapper(message):
            nonlocal status_code
            if message["type"] == "http.response.start":
                status_code = message["status"]
            await send(message)

        try:
            await self.app(scope, receive, send_wrapper)
        finally:
            process_time = (time.perf_counter() - start_perf) * 1000
            client = scope.get("client")
            client_host = client[0] if client else "unknown"

            logger.info(
                "[REQUEST] %s - %s %s - Status: %s - Time: %.2fms",
                client_host,
                scope.get("method"),
                scope.get("path"),
                status_code,
                process_time,
            )


# --- Khởi chạy cấu trúc Middleware thứ tự chuẩn Production ---
app.add_middleware(ASGIRequestLoggingMiddleware)

# --- CORS Configurations ---
if AppEnvironment.is_local_env(settings.APP_ENV):
    app.add_middleware(
        CORSMiddleware,
        allow_origins=["*"],
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
        expose_headers=["X-Error-Code"],
    )
elif AppEnvironment.is_remote_env(settings.APP_ENV):
    app.add_middleware(
        CORSMiddleware,
        allow_origin_regex=settings.ALLOWED_ORIGIN_REGEX,
        allow_credentials=True,
        allow_methods=["*"],
        allow_headers=["*"],
        expose_headers=["X-Error-Code"],
    )

app.include_router(routers.api_router)


@app.exception_handler(ResponseValidationError)
async def handle_response_validation_error(request: Request, exc: ResponseValidationError) -> JSONResponse:
    """Trả lỗi 500 có CORS headers thay vì để exception nổi lên ServerErrorMiddleware."""
    logger.error(
        "Response validation failed: method=%s path=%s",
        request.method,
        request.url.path,
    )
    return JSONResponse(status_code=500, content={"detail": "Internal server error"})


@app.get("/")
def read_root():
    return {"message": "BASE APP API", "version": "1.0.0"}


@app.get("/health")
def health_check():
    return {"status": "healthy"}


@app.get("/health/ready")
def readiness_check():
    checks: dict[str, str] = {}
    try:
        from sqlalchemy import text
        from app.core.database import engine
        with engine.connect() as connection:
            connection.execute(text("SELECT 1"))
        checks["postgres"] = "ok"
    except Exception:
        logger.exception("Readiness probe failed for PostgreSQL")
        checks["postgres"] = "error"
    if all(value == "ok" for value in checks.values()):
        return {"status": "ready", "checks": checks}
    from fastapi import HTTPException
    raise HTTPException(status_code=503, detail={"status": "not_ready", "checks": checks})
