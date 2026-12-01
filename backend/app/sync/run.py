"""Sync the catalog from the real CS-Cart database into catalog.db.

Replaces app/scraper/run.py: instead of parsing HTML, reads directly from the
client's slaider_cscart database (read-only) via app/sync/cscart_db.py.

Usage: python -m app.sync.run
"""

from sqlalchemy import text
from sqlalchemy.exc import OperationalError

from app.db import SessionLocal, engine
from app.migrations import migrate_product_category_text_to_translations
from app.models import Base, Category, CategoryTranslation, Product, ProductTranslation
from app.sync.category_map import CATEGORY_ROOTS
from app.sync.cscart_db import CscartSessionLocal
from app.sync.queries import (
    build_subcategory_titles,
    expand_category_roots,
    fetch_product_translations,
    fetch_products_for_categories,
)

# Keeps the old app category titles/icons — only the product source changes.
from app.config import CATEGORY_MAP

_TRACKED_FIELDS = (
    "brand",
    "price_lei",
    "availability",
    "stock_quantity",
    "image_url",
    "is_active",
)


def _ensure_is_active_column(db) -> None:
    try:
        db.execute(text("ALTER TABLE products ADD COLUMN is_active BOOLEAN DEFAULT 1"))
        db.commit()
    except OperationalError:
        # Column already exists — SQLite has no "ADD COLUMN IF NOT EXISTS".
        db.rollback()


def _differs(existing: Product, data: dict) -> bool:
    return any(getattr(existing, field) != data[field] for field in _TRACKED_FIELDS)


def run() -> None:
    Base.metadata.create_all(engine)

    db = SessionLocal()
    cscart_db = CscartSessionLocal()

    new_count = updated_count = unchanged_count = deactivated_count = 0

    try:
        _ensure_is_active_column(db)
        # A separate entrypoint from app/main.py, which never gets imported
        # here — so this needs to run its own copy of the schema migration
        # rather than relying on the web service having been restarted with
        # the new code first. See app/migrations.py's docstring: skipping
        # this is exactly what crashed this sync on production (2026-12-01)
        # with a NOT NULL violation on the old products.title column.
        migrate_product_category_text_to_translations(db)

        for category_id, category_info in CATEGORY_MAP.items():
            db.merge(Category(id=category_id, icon=category_info["icon"]))
            # Category titles are hand-curated in config.py (CATEGORY_MAP),
            # not read from CS-Cart — both "ru" and "ro" come from there.
            db.merge(
                CategoryTranslation(
                    category_id=category_id,
                    lang_code="ru",
                    title=category_info["title"],
                )
            )
            db.merge(
                CategoryTranslation(
                    category_id=category_id,
                    lang_code="ro",
                    title=category_info["title_ro"],
                )
            )
        db.commit()

        for category_id, roots in CATEGORY_ROOTS.items():
            title = CATEGORY_MAP[category_id]["title"]
            print(f"\n== {title} ({category_id}) ==")

            real_category_ids = expand_category_roots(cscart_db, roots)
            subcategory_titles = build_subcategory_titles(cscart_db, roots, lang_code="ru")
            subcategory_titles_ro = build_subcategory_titles(cscart_db, roots, lang_code="ro")
            products = fetch_products_for_categories(cscart_db, real_category_ids, subcategory_titles)
            translations_ro = fetch_product_translations(cscart_db, real_category_ids, lang_code="ro")
            print(f"  found {len(products)} products in {len(real_category_ids)} real categories")

            seen_ids: set[str] = set()
            for data in products:
                matched_category_id = data.pop("_matched_category_id")
                # title/description/subcategory aren't Product columns
                # anymore — they live in ProductTranslation for every
                # language, "ru" included (see app/models.py).
                ru_title = data.pop("title")
                ru_description = data.pop("description")
                ru_subcategory = data.pop("subcategory")
                data["category_id"] = category_id
                data["is_active"] = True
                seen_ids.add(data["id"])

                existing = db.get(Product, data["id"])
                if existing is None:
                    db.add(Product(**data))
                    new_count += 1
                elif _differs(existing, data):
                    db.merge(Product(**data))
                    updated_count += 1
                else:
                    unchanged_count += 1

                # Text fields always get an unconditional merge (no
                # diff-tracking, unlike the non-text Product fields above) —
                # cheap enough at this scale and keeps both languages'
                # handling identical.
                db.merge(
                    ProductTranslation(
                        product_id=data["id"],
                        lang_code="ru",
                        title=ru_title,
                        description=ru_description,
                        subcategory=ru_subcategory,
                    )
                )
                ro_text = translations_ro.get(data["id"])
                db.merge(
                    ProductTranslation(
                        product_id=data["id"],
                        lang_code="ro",
                        title=ro_text["title"] if ro_text else ru_title,
                        description=ro_text["description"] if ro_text else ru_description,
                        subcategory=subcategory_titles_ro.get(matched_category_id),
                    )
                )

            db.commit()

            # Soft-delete: products that used to be in this category but
            # weren't seen in this run (removed/disabled at the source).
            # Never hard-delete — WishlistItem/OrderItem reference Product by id.
            active_in_category = (
                db.query(Product)
                .filter(Product.category_id == category_id, Product.is_active == True)  # noqa: E712
                .all()
            )
            for product in active_in_category:
                if product.id not in seen_ids:
                    product.is_active = False
                    deactivated_count += 1
            db.commit()

        total_active = db.query(Product).filter(Product.is_active == True).count()  # noqa: E712
        print(
            f"\nDone. {new_count} new, {updated_count} updated, "
            f"{unchanged_count} unchanged, {deactivated_count} deactivated. "
            f"{total_active} active products in catalog.db"
        )
    finally:
        db.close()
        cscart_db.close()


if __name__ == "__main__":
    run()
