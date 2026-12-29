"""Requests per client in a sliding window, kept in memory.

Enough for one uvicorn process. With more processes it would need a shared store (Redis)
"""

from __future__ import annotations

import math
import threading
import time
from collections import deque

from fastapi import HTTPException, Request, status


class SlidingWindowLimiter:
    def __init__(self, max_requests: int, window_s: float, enabled: bool = True,
                 max_keys: int = 100_000) -> None:
        self.max_requests = max_requests
        self.window_s = window_s
        self.enabled = enabled
        self.max_keys = max_keys
        self._hits: dict[str, deque[float]] = {}
        self._lock = threading.Lock()

    def hit(self, key: str) -> float | None:
        """Counts a request. None if allowed, otherwise the seconds to wait."""
        if not self.enabled:
            return None
        now = time.monotonic()
        cutoff = now - self.window_s
        with self._lock:
            q = self._hits.get(key)
            if q is None:
                if len(self._hits) >= self.max_keys:
                    self._evict(cutoff)
                q = self._hits[key] = deque()
            while q and q[0] <= cutoff:
                q.popleft()
            if len(q) >= self.max_requests:
                return max(q[0] + self.window_s - now, 0.0)
            q.append(now)
            return None

    def _evict(self, cutoff: float) -> None:
        # memory must not grow forever: drop the clients that are quiet
        stale = [k for k, q in self._hits.items() if not q or q[-1] <= cutoff]
        for k in stale:
            del self._hits[k]
        if len(self._hits) >= self.max_keys:
            for k in sorted(self._hits, key = lambda k: self._hits[k][-1])[: self.max_keys // 10]:
                del self._hits[k]

    def check(self, key: str) -> None:
        wait = self.hit(key)
        if wait is not None:
            raise HTTPException(status.HTTP_429_TOO_MANY_REQUESTS,
                                detail = "Troppe richieste, riprova più tardi",
                                headers = {"Retry-After": str(max(1, math.ceil(wait)))})


def client_ip(request: Request) -> str:
    # behind a reverse proxy uvicorn needs --proxy-headers, or every client has the proxy's IP
    return request.client.host if request.client else "unknown"

def lookup_rate_limit(request: Request) -> None:
    request.app.state.lookup_limiter.check(client_ip(request))


def auth_rate_limit(request: Request) -> None:
    # the path in the key: signing in doesn't use up the atetmpts of the other routes
    request.app.state.auth_limiter.check(f"{request.url.path}|{client_ip(request)}")
