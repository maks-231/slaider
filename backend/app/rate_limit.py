"""In-memory per-process login rate limiting.

Deliberately not nginx `limit_req` or a `slowapi`/Redis-backed limiter: the
production VestaCP server's nginx config for `/app/api/`/`/admin/` has been
silently wiped by the Vesta panel before (see CLAUDE.md), and the backend
runs as a single uvicorn process with no workers, so a plain in-memory
sliding window is both durable and sufficient — it also works unmodified in
local dev, which has no nginx in front at all.
"""

import threading
import time
from collections import defaultdict

from fastapi import HTTPException, Request

_lock = threading.Lock()
_attempts: dict[str, list[float]] = defaultdict(list)


def _client_ip(request: Request) -> str:
    # Set by nginx on the production reverse proxy (not by the current local
    # dev setup, which has no proxy in front) — without this, every prod
    # request would look like it comes from 127.0.0.1 (nginx's proxy_pass
    # target) and the limiter would rate-limit all customers as one.
    forwarded = request.headers.get("x-forwarded-for")
    if forwarded:
        return forwarded.split(",")[0].strip()
    return request.client.host if request.client else "unknown"


def rate_limit(key_prefix: str, max_attempts: int, window_seconds: int):
    """FastAPI dependency factory: raises 429 past max_attempts per window."""

    def dependency(request: Request) -> None:
        key = f"{key_prefix}:{_client_ip(request)}"
        now = time.monotonic()
        with _lock:
            attempts = _attempts[key]
            cutoff = now - window_seconds
            while attempts and attempts[0] < cutoff:
                attempts.pop(0)
            if len(attempts) >= max_attempts:
                raise HTTPException(status_code=429, detail="Too many attempts, try again later")
            attempts.append(now)

    return dependency


def _reset_for_tests() -> None:
    with _lock:
        _attempts.clear()
