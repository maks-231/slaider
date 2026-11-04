import re

from app.config import KNOWN_BRANDS
from app.scraper.http import fetch_soup

_PRICE_ID_RE = re.compile(r"discounted_price_(\d+)")
_CODE_ID_RE = re.compile(r"product_code_(\d+)")
_NBSP_RE = re.compile(r"[ \s]+")


def _parse_price(soup) -> tuple[int | None, str | None]:
    """Returns (price_lei, sku) — the product id is embedded in the price span's id."""
    price_span = soup.select_one('span[id^="discounted_price_"]')
    if price_span is None:
        return None, None
    match = _PRICE_ID_RE.search(price_span["id"])
    sku = match.group(1) if match else None
    digits = _NBSP_RE.sub("", price_span.get_text())
    try:
        return int(digits), sku
    except ValueError:
        return None, sku


def _parse_sku_fallback(soup) -> str | None:
    code_span = soup.select_one('span[id^="product_code_"]')
    if code_span is None:
        return None
    match = _CODE_ID_RE.search(code_span["id"])
    return match.group(1) if match else None


def _parse_title(soup) -> str | None:
    h1 = soup.select_one("h1 bdi") or soup.select_one("h1")
    if h1 is None:
        return None
    return h1.get_text(strip=True)


def _parse_availability(soup) -> str:
    stock_span = soup.select_one(".ty-qty-in-stock")
    if stock_span is None:
        return "ON_ORDER"
    text = stock_span.get_text(strip=True).lower()
    if "нет" in text:
        return "ON_ORDER"
    if "наличии" in text:
        return "IN_STOCK"
    return "ON_ORDER"


def _parse_description(soup) -> str | None:
    desc = soup.select_one(".content-description")
    if desc is None:
        return None
    text = desc.get_text(strip=True, separator=" ")
    return text or None


def _parse_image(soup) -> str | None:
    meta = soup.select_one('meta[property="og:image"]')
    if meta is None:
        return None
    url = meta.get("content")
    return url or None


def _guess_brand(title: str) -> str | None:
    for brand in KNOWN_BRANDS:
        if re.search(rf"\b{re.escape(brand)}\b", title, re.IGNORECASE):
            return brand
    return None


def parse_product(url: str, category_id: str) -> dict | None:
    soup = fetch_soup(url)

    title = _parse_title(soup)
    if not title:
        return None

    price_lei, sku = _parse_price(soup)
    if sku is None:
        sku = _parse_sku_fallback(soup)
    if sku is None:
        return None

    return {
        "id": sku,
        "category_id": category_id,
        "brand": _guess_brand(title),
        "title": title,
        "price_lei": price_lei,
        "availability": _parse_availability(soup),
        "stock_quantity": None,  # the site never shows an exact quantity
        "description": _parse_description(soup),
        "image_url": _parse_image(soup),
        "source_url": url,
    }
