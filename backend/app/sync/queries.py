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


def build_subcategory_titles(
    db: Session, roots: list[int], lang_code: str = "ru"
) -> dict[int, str | None]:
    """Maps every real category_id under each root to a useful "subcategory"
    bucket title, using one of two strategies depending on how many CS-Cart
    roots this app category has:

    - **Single root** (e.g. "Комплектующие" -> [83976]): the root itself is
      a broad umbrella, so the useful split is one level down — its depth-1
      descendant's title ("Жесткие диски"/"Мониторы"/"Материнская
      плата"/...). Going all the way to the real leaf (the first version of
      this) produced 71 near-unusable, often brand-named buckets instead
      (e.g. "DELL"/"Asus"/"Samsung" as monitor-brand leaves, duplicating the
      existing brand filter).
    - **Multiple roots** (e.g. audio -> [3209 "Наушники", 2262 "Колонки",
      95742 "Bluetooth Наушники"], or appliances -> ["Крупнобытовая
      техника", "Мелкобытовая техника", "COMFORT / Кондиционеры"]): the
      roots themselves already split by product type — these app
      categories were deliberately mapped to several roots for exactly that
      reason (see category_map.py). Going a level deeper here lands on
      brand-level leaves instead (e.g. "Hoco"/"Sennheiser" under
      "Наушники"), so the root's own title is the useful bucket, regardless
      of how deep the product's actual leaf category sits.

    Confirmed by inspecting the real id_path tree directly against
    slaider_cscart for both shapes before picking this rule.
    """
    if not roots:
        return {}

    # A root's own id_path includes its full ancestor chain (e.g. "3111/3209"
    # for the audio root 3209, which hangs under parent 3111) — not just the
    # bare id — same gotcha expand_category_roots() already guards against.
    # Resolve each root's real id_path first, then match descendants by that.
    root_paths = dict(
        db.execute(
            text("SELECT category_id, id_path FROM cscart_categories WHERE category_id IN :roots"),
            {"roots": tuple(roots)},
        ).fetchall()
    )

    rows = db.execute(
        text(
            """
            SELECT c.category_id, c.id_path, cd.category
            FROM cscart_categories c
            JOIN cscart_category_descriptions cd
                ON cd.category_id = c.category_id AND cd.lang_code = :lang_code
            """
        ),
        {"lang_code": lang_code},
    ).fetchall()

    by_path = {row.id_path: row.category for row in rows}
    result: dict[int, str | None] = {}
    single_root = len(roots) == 1

    for root in roots:
        root_path = root_paths.get(root)
        if root_path is None:
            continue
        root_title = by_path.get(root_path)
        for row in rows:
            if row.id_path == root_path:
                # Filed directly on the root: with one root that's the whole
                # umbrella itself (no finer bucket); with several roots the
                # root's own title already is the finer bucket.
                result[row.category_id] = None if single_root else root_title
            elif row.id_path.startswith(root_path + "/"):
                if single_root:
                    relative = row.id_path[len(root_path) + 1 :]
                    depth1_path = f"{root_path}/{relative.split('/')[0]}"
                    result[row.category_id] = by_path.get(depth1_path)
                else:
                    result[row.category_id] = root_title

    return result


def fetch_products_for_categories(
    db: Session, category_ids: list[int], subcategory_titles: dict[int, str | None]
) -> list[dict]:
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
                i.image_path,
                pc.category_id AS matched_category_id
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
                "subcategory": subcategory_titles.get(row.matched_category_id),
                "title": row.title,
                "price_lei": price_lei,
                "availability": "IN_STOCK" if row.amount and row.amount > 0 else "ON_ORDER",
                "stock_quantity": int(row.amount) if row.amount is not None else None,
                "description": description,
                "image_url": image_url,
                # Not a Product column — run.py pops this before Product(**data).
                # Carried through so run.py can look up the RO subcategory title
                # for the same matched category without re-querying.
                "_matched_category_id": row.matched_category_id,
            }
        )

    return products


def fetch_product_translations(
    db: Session, category_ids: list[int], lang_code: str
) -> dict[str, dict]:
    """Lightweight per-language title/description lookup for the given real
    CS-Cart category ids — mirrors the description half of
    fetch_products_for_categories() above (same HTML-stripping), without the
    price/stock/image joins, since those aren't language-dependent.

    Returns {product_id (str): {"title": ..., "description": ...}}.
    """
    if not category_ids:
        return {}

    rows = db.execute(
        text(
            """
            SELECT DISTINCT
                d.product_id,
                d.product AS title,
                d.full_description,
                d.short_description
            FROM cscart_product_descriptions d
            JOIN cscart_products_categories pc
                ON pc.product_id = d.product_id AND pc.category_id IN :category_ids
            WHERE d.lang_code = :lang_code
            """
        ),
        {"category_ids": tuple(category_ids), "lang_code": lang_code},
    ).fetchall()

    return {
        str(row.product_id): {
            "title": row.title,
            "description": _strip_html(row.full_description) or _strip_html(row.short_description),
        }
        for row in rows
    }
