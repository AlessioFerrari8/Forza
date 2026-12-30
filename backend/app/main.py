"""FastAPI application factory."""

from __future__ import annotations

import json
import logging
from contextlib import asynccontextmanager

import httpx
from fastapi import FastAPI, Request, Response
from fastapi.exceptions import RequestValidationError

from app.bodylimit import BodySizeLimit
from app.config import APP_VERSION, Settings
from app.db import MEMORY, Base, make_engine, make_session_factory
from app.ratelimit import SlidingWindowLimiter
from app.routers import account, auth, foods, health, sync
from app.security import PasswordService, TokenService
from app.services.off import OffClient

log = logging.getLogger("forza")


def create_app(settings: Settings | None = None, *,
               off_transport: httpx.BaseTransport | None = None) -> FastAPI:
    settings = settings or Settings()
    engine = make_engine(settings.database_url)
    if settings.database_url in MEMORY:
        # only tests
        Base.metadata.create_all(engine)

    @asynccontextmanager
    async def lifespan(app: FastAPI):
        if not settings.off_contact:
            log.warning("FORZA_OFF_CONTACT is not set: OFF asks for a contact in the User-Agent")
        yield
        app.state.off.close()
        engine.dispose()

    is_prod = settings.env == "production"
    app = FastAPI(
        title = "Forza API",
        version = APP_VERSION,
        description = "Accounts, sync and food data for the Forza app. Foods from Open Food Facts (ODbL)",
        lifespan = lifespan,
        docs_url = None if is_prod else "/docs",
        redoc_url = None,
        openapi_url = None if is_prod else "/openapi.json",
    )
    app.state.settings = settings
    app.state.session_factory = make_session_factory(engine)
    app.state.off = OffClient(settings, transport = off_transport)
    app.state.passwords = PasswordService(settings)
    app.state.tokens = TokenService(settings)
    app.state.auth_limiter = SlidingWindowLimiter(
        settings.rate_limit_auth_requests, settings.rate_limit_auth_window_s,
        enabled = settings.rate_limit_enabled
    )
    app.state.lookup_limiter = SlidingWindowLimiter(
        settings.rate_limit_lookup_requests, settings.rate_limit_lookup_window_s,
        enabled = settings.rate_limit_enabled
    )

    app.add_middleware(BodySizeLimit, max_bytes = settings.max_body_bytes)

    @app.middleware("http")
    async def security_headers(request: Request, call_next):
        response = await call_next(request)
        response.headers.setdefault("X-Content-Type-Options", "nosniff")
        response.headers.setdefault("X-Frame-Options", "DENY")
        response.headers.setdefault("Referrer-Policy", "no-referrer")
        if request.url.path.startswith("/v1"):
            # the app keeps its own copy: no proxy in between should
            response.headers.setdefault("Cache-Control", "no-store")
        if is_prod:
            response.headers.setdefault("Strict-Transport-Security", "max-age=63072000; includeSubDomains")
        return response

    @app.exception_handler(RequestValidationError)
    async def validation_error(_: Request, exc: RequestValidationError) -> Response:
        # the default handler sends back the `input`: with NaN or broken unicode it can't even be JSON (500)
        detail = [{"type": e["type"], "loc": list(e["loc"]), "msg": e["msg"]} for e in exc.errors()]
        return Response(json.dumps({"detail": detail}), status_code = 422, media_type = "application/json")



    for r in (health.router, auth.router, account.router, sync.router, foods.router):
        app.include_router(r, prefix = "/v1")

    return app


def get_app() -> FastAPI:
    """Entry point for uvicorn: `uvicorn app.main:get_app --factory`."""
    logging.basicConfig(level=logging.INFO)
    return create_app()
