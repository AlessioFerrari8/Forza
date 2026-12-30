"""Refuses requests that are too big

uvicorn has no limit and FastAPI reads the whole body before checking the token: without this, anybody
could fill the memory of the server
"""

from __future__ import annotations

from fastapi import HTTPException, status
from fastapi.responses import JSONResponse
from starlette.types import ASGIApp, Message, Receive, Scope, Send

_TOO_BIG = "Richiesta troppo grande"

class BodySizeLimit:
    def __init__(self, app: ASGIApp, max_bytes: int) -> None:
        self.app = app
        self.max_bytes = max_bytes

    async def __call__(self, scope: Scope, receive: Receive, send: Send) -> None:
        if scope["type"] != "http":
            await self.app(scope, receive, send)
            return
        declared = dict(scope["headers"]).get(b"content-length", b"")
        if declared.isdigit() and int(declared) > self.max_bytes:
            response = JSONResponse({"detail": _TOO_BIG}, status_code = status.HTTP_413_CONTENT_TOO_LARGE)
            await response(scope, receive, send)
            return

        seen = 0

        async def counted() -> Message:
            # a body sent in chunks has no declared size: count it while it arrives
            nonlocal seen
            message = await receive()
            seen += len(message.get("body", b""))
            if seen > self.max_bytes:
                raise HTTPException(status.HTTP_413_CONTENT_TOO_LARGE, detail = _TOO_BIG)
            return message

        await self.app(scope, counted, send)
