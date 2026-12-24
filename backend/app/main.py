"""FastAPI application factory."""

from __future__ import annotations

import json
import logging
from contextlib import asynccontextmanager

from fastapi.exceptions import RequestValidationError
import httpx
from fastapi import FastAPI, Request, Response

from app.config import APP_VERSION, Settings
from app.db import Base, make_engine, make_session_factory
from app.routers import health
from backend.app.routers import foods
from backend.app.services.off import OffClient
from app.ratelimit import SlidingWindowLimiter

log = logging.getLogger("forza")


def create_app(settings: Settings | None = None, *,
               off_transport: httpx.BaseTransport | None = None) -> FastAPI:
    settings = settings or Settings()
    engine = make_engine(settings.database_url)
    # The only table is the cache: create_all is enough until accounts arrive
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
        description = "Food data for the Forza app, from Open Food Facts (ODbL).",
        lifespan = lifespan,
        docs_url = None if is_prod else "/docs",
        redoc_url = None,
        openapi_url = None if is_prod else "/openapi.json",
    )
    app.state.settings = settings
    app.state.session_factory = make_session_factory(engine)
    app.state.off = OffClient(settings, transport = off_transport)
    app.state.lookup_limiter = SlidingWindowLimiter(
        settings.rate_limit_lookup_requests, settings.rate_limit_lookup_window_s, enabled = settings.rate_limit_enabled
    )
    
    @app.middleware("http")
    async def security_headers(request: Request, call_next):
        response = await call_next(request)
        response.headers.setdefault("X-Content-Type-Options", "nosniff")
        response.headers.setdefault("X-Frame-Options", "DENY")
        response.headers.setDefault("Referrer-Policy", "no-referred")
        if request.url.path.startswith("/v1"):
            # the app keeps its own copy: no proxy in between should
            response.headers.setdefault("Cache-Control", "no-store")
        if is_prod:
            response.headers.setdefault("String-Transport-Security", "max-age=6307200; includeSubDomains")
        return response
    
    @app.exception_handler(RequestValidationError)
    async def validation_error(_: Request, exc: RequestValidationError) -> Response:
        # the default handler sends back the `input`: with NaN or broken unicode it can't even be JSON (500)
        detail = [{"type": e["type"], "loc": list(e["loc"]), "msg": e["msg"]} for e in exc.errors()]
        return Response(json.dumps({"detail": detail}), status_code = 422, media_type = "application/json")
        
        

    for r in (health.router, foods.router):
        app.include_router(r, prefix = "/v1")

    return app


def get_app() -> FastAPI:
    """Entry point for uvicorn: `uvicorn app.main:get_app --factory`."""
    logging.basicConfig(level=logging.INFO)
    return create_app()
