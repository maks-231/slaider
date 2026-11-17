"""Raw SQL against the real CS-Cart database — no ORM models for their schema,
just plain SELECTs mapped into the same dict shape the old scraper produced
(see app/scraper/product_detail.py's parse_product() return value).
"""

from bs4 import BeautifulSoup
from sqlalchemy import text
from sqlalchemy.orm import Session

from app.config import CSCART_PUBLIC_BASE_URL, KNOWN_BRANDS

import re

_BRAND_RE = {brand: re.compile(rf"\b{re.escape(brand)}\b", re.IGNORECASE) for brand in KNOWN_BRANDS}


def expand_category_roots(db: Session, roots: list[int]) -> list[int]:
    """Given root category_id(s), return root + all descendants via id_path."""
    if not roots:
        return []

    # id_path includes the full ancestor chain (e.g. "3111/3209"), so a plain
    # "id_path LIKE '<root>/%'" only works when root is itself top-level.
    # Safer: resolve each root's own id_path first, then match by that exact
    # prefix for descendants (confirmed against a real schema bug we hit
    # while resolving the audio category — see CATEGORY_ROOTS docstring).
    root_paths = db.execute(
        text("SELECT category_id, id_path FROM cscart_categories WHERE category_id IN :roots"),
        {"roots": tuple(roots)},
    ).fetchall()

    all_rows = db.execute(text("SELECT category_id, id_path FROM cscart_categories")).fetchall()

    result_ids: set[int] = set()
    for root_id, root_path in root_paths:
        result_ids.add(root_id)
        for category_id, id_path in all_rows:
            if id_path == root_path or id_path.startswith(root_path + "/"):
                result_ids.add(category_id)

    return list(result_ids)


def _strip_html(raw: str | None) -> str | None:
    if not raw:
        return None
    text_only = BeautifulSoup(raw, "lxml").get_text(strip=True, separator=" ")
    return text_only or None


def _guess_brand(title: str) -> str | None:
    for brand, pattern in _BRAND_RE.items():
        if pattern.search(title):
            return brand
    return None


def fetch_products_for_categories(db: Session, category_ids: list[int]) -> list[dict]:
    """Returns product dicts in the same shape as scraper.product_detail.parse_product()."""
    if not category_ids:
        return []

    rows = db.execute(
        text(
            """
            SELECT
                p.product_id,
                pp.price,
                p.amount,
                d.product AS title,
                d.full_description,
                d.short_description,
                i.image_path
            FROM cscart_products p
            JOIN cscart_product_descriptions d
                ON d.product_id = p.product_id AND d.lang_code = 'ru'
            JOIN cscart_products_categories pc
                ON pc.product_id = p.product_id AND pc.category_id IN :category_ids
            LEFT JOIN cscart_product_prices pp
                ON pp.product_id = p.product_id AND pp.lower_limit = 1 AND pp.usergroup_id = 0
            LEFT JOIN cscart_images_links il
                ON il.object_id = p.product_id AND il.object_type = 'product' AND il.type = 'M'
            LEFT JOIN cscart_images i
                ON i.image_id = il.detailed_id
            WHERE p.status = 'A'
            GROUP BY p.product_id
            """
        ),
        {"category_ids": tuple(category_ids)},
    ).fetchall()

    products = []
    for row in rows:
        price_lei = int(row.price) if row.price else None
        description = _strip_html(row.full_description) or _strip_html(row.short_description)
        # Always folder 0: cscart_products.company_id is 1 for every product on
        # this install (single storefront, not actually multi-vendor), but the
        # real uploaded image files live under the default company_id=0 folder
        # regardless — confirmed every active product's image resolves there,
        # while the "1" folder only has a partial, unreliable subset.
        image_url = (
            f"{CSCART_PUBLIC_BASE_URL}/images/detailed/0/{row.image_path}"
            if row.image_path
            else None
        )

        products.append(
            {
                "id": str(row.product_id),
                "brand": _guess_brand(row.title),
                "title": row.title,
                "price_lei": price_lei,
                "availability": "IN_STOCK" if row.amount and row.amount > 0 else "ON_ORDER",
                "stock_quantity": int(row.amount) if row.amount is not None else None,
                "description": description,
                "image_url": image_url,
            }
        )

    return products
