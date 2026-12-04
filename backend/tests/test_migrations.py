import pytest
from sqlalchemy import create_engine, text
from sqlalchemy.orm import sessionmaker

from app.migrations import migrate_product_category_text_to_translations
from app.models import Base


@pytest.fixture
def legacy_schema_session():
    engine = create_engine("sqlite:///:memory:", connect_args={"check_same_thread": False})
    Base.metadata.create_all(bind=engine)

    with engine.begin() as conn:
        conn.execute(text("DROP TABLE products"))
        conn.execute(text("DROP TABLE categories"))
        conn.execute(
            text(
                """
                CREATE TABLE categories (
                    id VARCHAR NOT NULL PRIMARY KEY,
                    icon VARCHAR NOT NULL,
                    title VARCHAR NOT NULL
                )
                """
            )
        )
        conn.execute(
            text(
                """
                CREATE TABLE products (
                    id VARCHAR NOT NULL PRIMARY KEY,
                    category_id VARCHAR NOT NULL,
                    brand VARCHAR,
                    price_lei INTEGER,
                    availability VARCHAR NOT NULL,
                    stock_quantity INTEGER,
                    image_url VARCHAR,
                    is_active BOOLEAN NOT NULL,
                    scraped_at DATETIME NOT NULL,
                    title VARCHAR NOT NULL,
                    description TEXT,
                    subcategory VARCHAR
                )
                """
            )
        )
        conn.execute(
            text(
                "INSERT INTO categories (id, icon, title) VALUES ('laptops', 'LAPTOPS', 'Ноутбуки')"
            )
        )
        conn.execute(
            text(
                """
                INSERT INTO products
                    (id, category_id, brand, price_lei, availability, stock_quantity,
                     image_url, is_active, scraped_at, title, description, subcategory)
                VALUES
                    ('p1', 'laptops', 'Asus', 1000, 'IN_STOCK', 5, NULL, 1,
                     '2026-01-01', 'Ноутбук Asus', 'Хороший ноутбук', 'Ноутбуки')
                """
            )
        )

    SessionLocal = sessionmaker(bind=engine)
    session = SessionLocal()
    yield session
    session.close()


def test_migration_backfills_ru_translation_from_old_columns(legacy_schema_session):
    db = legacy_schema_session
    migrate_product_category_text_to_translations(db)

    row = db.execute(
        text(
            "SELECT title, description, subcategory FROM product_translations "
            "WHERE product_id = 'p1' AND lang_code = 'ru'"
        )
    ).first()
    assert row == ("Ноутбук Asus", "Хороший ноутбук", "Ноутбуки")

    category_row = db.execute(
        text(
            "SELECT title FROM category_translations WHERE category_id = 'laptops' AND lang_code = 'ru'"
        )
    ).first()
    assert category_row == ("Ноутбуки",)


def test_migration_drops_old_text_columns(legacy_schema_session):
    db = legacy_schema_session
    migrate_product_category_text_to_translations(db)

    product_columns = {row[1] for row in db.execute(text("PRAGMA table_info(products)")).fetchall()}
    assert "title" not in product_columns
    assert "description" not in product_columns
    assert "subcategory" not in product_columns

    category_columns = {
        row[1] for row in db.execute(text("PRAGMA table_info(categories)")).fetchall()
    }
    assert "title" not in category_columns


def test_migration_preserves_non_text_columns(legacy_schema_session):
    db = legacy_schema_session
    migrate_product_category_text_to_translations(db)

    row = db.execute(
        text("SELECT category_id, brand, price_lei, is_active FROM products WHERE id = 'p1'")
    ).first()
    assert row == ("laptops", "Asus", 1000, 1)


def test_migration_is_idempotent(legacy_schema_session):
    db = legacy_schema_session
    migrate_product_category_text_to_translations(db)
    migrate_product_category_text_to_translations(db)

    count = db.execute(
        text(
            "SELECT COUNT(*) FROM product_translations WHERE product_id = 'p1' AND lang_code = 'ru'"
        )
    ).scalar()
    assert count == 1


def test_migration_does_not_overwrite_an_existing_ru_translation(legacy_schema_session):
    db = legacy_schema_session
    db.execute(
        text(
            "INSERT INTO product_translations (product_id, lang_code, title, description, subcategory) "
            "VALUES ('p1', 'ru', 'Уже переведено', NULL, NULL)"
        )
    )
    db.commit()

    migrate_product_category_text_to_translations(db)

    row = db.execute(
        text(
            "SELECT title FROM product_translations WHERE product_id = 'p1' AND lang_code = 'ru'"
        )
    ).first()
    assert row == ("Уже переведено",)
