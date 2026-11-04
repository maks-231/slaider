import time

import httpx
from bs4 import BeautifulSoup

from app.config import REQUEST_DELAY_SECONDS, REQUEST_TIMEOUT_SECONDS, USER_AGENT

_last_request_at: float = 0.0


def fetch_soup(url: str) -> BeautifulSoup:
    """Fetch a URL and parse it, throttling requests to be a polite scraper."""
    global _last_request_at
    elapsed = time.monotonic() - _last_request_at
    if elapsed < REQUEST_DELAY_SECONDS:
        time.sleep(REQUEST_DELAY_SECONDS - elapsed)

    response = httpx.get(
        url,
        headers={"User-Agent": USER_AGENT},
        timeout=REQUEST_TIMEOUT_SECONDS,
        follow_redirects=True,
    )
    _last_request_at = time.monotonic()
    response.raise_for_status()
    return BeautifulSoup(response.text, "lxml")
