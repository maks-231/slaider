import re

from app.config import BASE_URL, MAX_PRODUCTS_PER_SEED_PATH
from app.scraper.http import fetch_soup


def _page_url(seed_path: str, page: int) -> str:
    if page == 1:
        return f"{BASE_URL}/{seed_path}/"
    return f"{BASE_URL}/{seed_path}/page-{page}/"


def _extract_product_urls(soup) -> list[str]:
    urls = []
    for a in soup.select("a.product-title[href]"):
        urls.append(a["href"])
    return urls


def _max_page_number(soup, seed_path: str) -> int:
    pattern = re.compile(rf"{re.escape(seed_path)}/page-(\d+)/?$")
    max_page = 1
    for a in soup.select("a[href]"):
        match = pattern.search(a["href"])
        if match:
            max_page = max(max_page, int(match.group(1)))
    return max_page


def collect_product_urls(seed_path: str, max_products: int = MAX_PRODUCTS_PER_SEED_PATH) -> list[str]:
    """Crawl a category's pagination and return unique product detail URLs."""
    first_page_soup = fetch_soup(_page_url(seed_path, 1))
    urls = list(dict.fromkeys(_extract_product_urls(first_page_soup)))
    max_page = _max_page_number(first_page_soup, seed_path)

    page = 2
    while page <= max_page and len(urls) < max_products:
        soup = fetch_soup(_page_url(seed_path, page))
        for url in _extract_product_urls(soup):
            if url not in urls:
                urls.append(url)
        page += 1

    return urls[:max_products]
