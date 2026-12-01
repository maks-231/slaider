"""Schema migrations shared between the two entrypoints that touch
products/categories directly: app/main.py (web server, runs this at import
time) and app/sync/run.py (CLI catalog sync, runs this at the start of
run()). Used to live only in main.py, which meant running the sync without
ever having restarted the web service first left it working against the
old schema — a real incident on production (2026-12-01), see this
function's own docstring.
"""

from sqlalchemy import text
from sqlalchemy.orm import Session


def migrate_product_category_text_to_translations(db: Session) -> None:
    """One-time schema migration (2026-12-01): title/description/subcategory
    moved off Product/Category and into ProductTranslation/
    CategoryTranslation for every language, "ru" included — see
    app/models.py's docstrings for why. Backfills "ru" translation rows
    from the old columns, then drops the old columns via the classic
    SQLite table-rebuild (CREATE new table -> copy rows -> DROP old ->
    RENAME), never `ALTER TABLE ... DROP COLUMN`.

    Two things went wrong before landing on this shape, both found by
    actually running this against the production server, not just
    locally:

    1. `ALTER TABLE ... DROP COLUMN` (SQLite 3.35+) worked fine on the dev
       machine's SQLite 3.46.1 but crash-looped the production service —
       its Python was rebuilt from source there against a much older
       bundled SQLite with no DROP COLUMN support at all
       ("near DROP: syntax error"). The rebuild-via-temp-table approach
       below only ever uses CREATE/INSERT/DROP TABLE/RENAME, which have
       existed in SQLite forever — no version floor.
    2. Leaving the old columns in place *without* dropping them (the fix
       that followed the above) seemed harmless — `Product`/`Category`
       don't map them anymore, so normal ORM reads/writes never touch
       them — but `products.title`/`categories.title` were originally
       declared NOT NULL with no default. Every INSERT for a genuinely
       *new* product (`app/sync/run.py`'s `db.add(Product(**data))` path,
       which naturally omits `title` since the ORM class has no such
       attribute anymore) violated that constraint and crashed the sync
       the moment it hit a product this install hadn't seen before. Not
       hit immediately because most products already existed and only
       went through the `db.merge()` (update) path, which never touches
       unmapped columns either way.
    3. This function originally lived only in app/main.py, called once at
       import time — fine for the web server, but app/sync/run.py is a
       separate `python -m` entrypoint that never imports app.main, so
       running the sync without the web service having been restarted
       with the new code first still hit the old schema. Moved here so
       both entrypoints call the same function explicitly.

    Idempotent — guarded by `PRAGMA table_info`, so both the backfill and
    the rebuild are no-ops once a table no longer has the old columns.
    Safe to call at the start of every run of either entrypoint."""
    columns = {row[1] for row in db.execute(text("PRAGMA table_info(products)")).fetchall()}
    if "title" in columns:
        db.execute(
            text(
                """
                INSERT INTO product_translations (product_id, lang_code, title, description, subcategory)
                SELECT id, 'ru', title, description, subcategory FROM products
                WHERE id NOT IN (
                    SELECT product_id FROM product_translations WHERE lang_code = 'ru'
                )
                """
            )
        )
        db.commit()
        db.execute(text("DROP TABLE IF EXISTS products_new"))
        db.execute(
            text(
                """
                CREATE TABLE products_new (
                    id VARCHAR NOT NULL,
                    category_id VARCHAR NOT NULL,
                    brand VARCHAR,
                    price_lei INTEGER,
                    availability VARCHAR NOT NULL,
                    stock_quantity INTEGER,
                    image_url VARCHAR,
                    is_active BOOLEAN NOT NULL,
                    scraped_at DATETIME NOT NULL,
                    PRIMARY KEY (id),
                    FOREIGN KEY(category_id) REFERENCES categories (id)
                )
                """
            )
        )
        db.execute(
            text(
                """
                INSERT INTO products_new
                    (id, category_id, brand, price_lei, availability, stock_quantity, image_url, is_active, scraped_at)
                SELECT id, category_id, brand, price_lei, availability, stock_quantity, image_url, is_active, scraped_at
                FROM products
                """
            )
        )
        db.execute(text("DROP TABLE products"))
        db.execute(text("ALTER TABLE products_new RENAME TO products"))
        db.commit()

    category_columns = {
        row[1] for row in db.execute(text("PRAGMA table_info(categories)")).fetchall()
    }
    if "title" in category_columns:
        db.execute(
            text(
                """
                INSERT INTO category_translations (category_id, lang_code, title)
                SELECT id, 'ru', title FROM categories
                WHERE id NOT IN (
                    SELECT category_id FROM category_translations WHERE lang_code = 'ru'
                )
                """
            )
        )
        db.commit()
        db.execute(text("DROP TABLE IF EXISTS categories_new"))
        db.execute(
            text(
                """
                CREATE TABLE categories_new (
                    id VARCHAR NOT NULL,
                    icon VARCHAR NOT NULL,
                    PRIMARY KEY (id)
                )
                """
            )
        )
        db.execute(text("INSERT INTO categories_new (id, icon) SELECT id, icon FROM categories"))
        db.execute(text("DROP TABLE categories"))
        db.execute(text("ALTER TABLE categories_new RENAME TO categories"))
        db.commit()
