"""Catalog-content localization — resolving which language to serve and
building ProductOut/CategoryOut from the language-independent Product/
Category row plus the matching ProductTranslation/CategoryTranslation row.
See app/models.py for why there's no title/description/subcategory on
Product/Category themselves — every language, "ru" included, is resolved
the same way here.
"""

from fastapi import Header
from sqlalchemy.orm import Session

from app.models import Category, CategoryTranslation, Product, ProductTranslation
from app.schemas import CategoryOut, ProductOut

_SUPPORTED_LANGS = {"ru", "ro"}


def get_lang(accept_language: str | None = Header(default=None)) -> str:
    """No header (every currently-deployed client) -> "ru", unchanged
    behavior. Only a client that explicitly sends Accept-Language: ro gets
    Romanian content."""
    if accept_language:
        code = accept_language.strip().lower()[:2]
        if code in _SUPPORTED_LANGS:
            return code
    return "ru"


def _fetch_translations(
    model, id_field, ids: list[str], lang: str, db: Session
) -> dict[str, object]:
    if not ids:
        return {}
    rows = (
        db.query(model)
        .filter(model.lang_code == lang, id_field.in_(ids))
        .all()
    )
    return {getattr(row, id_field.key): row for row in rows}


def localize_products(products: list[Product], lang: str, db: Session) -> list[ProductOut]:
    if not products:
        return []

    ids = [p.id for p in products]
    # "ru" is the guaranteed-complete baseline (every product has a "ru"
    # translation row) — the requested language overlays it when present,
    # falling back to "ru" per-field for any product the sync hasn't
    # translated into the requested language yet.
    base = _fetch_translations(ProductTranslation, ProductTranslation.product_id, ids, "ru", db)
    overlay = (
        _fetch_translations(ProductTranslation, ProductTranslation.product_id, ids, lang, db)
        if lang != "ru"
        else {}
    )

    result = []
    for product in products:
        b = base.get(product.id)
        o = overlay.get(product.id)
        result.append(
            ProductOut(
                id=product.id,
                category_id=product.category_id,
                brand=product.brand,
                subcategory=(o.subcategory if o else None) or (b.subcategory if b else None),
                title=(o.title if o else None) or (b.title if b else ""),
                price_lei=product.price_lei,
                availability=product.availability,
                stock_quantity=product.stock_quantity,
                description=(o.description if o else None) or (b.description if b else None),
                image_url=product.image_url,
            )
        )
    return result


def localize_categories(categories: list[Category], lang: str, db: Session) -> list[CategoryOut]:
    if not categories:
        return []

    ids = [c.id for c in categories]
    base = _fetch_translations(CategoryTranslation, CategoryTranslation.category_id, ids, "ru", db)
    overlay = (
        _fetch_translations(CategoryTranslation, CategoryTranslation.category_id, ids, lang, db)
        if lang != "ru"
        else {}
    )

    result = []
    for category in categories:
        b = base.get(category.id)
        o = overlay.get(category.id)
        result.append(
            CategoryOut(
                id=category.id,
                title=(o.title if o else None) or (b.title if b else ""),
                icon=category.icon,
            )
        )
    return result


def get_product_title(product_id: str, lang: str, db: Session) -> str:
    """Single-product title lookup for call sites that need plain text, not
    a ProductOut — e.g. snapshotting an order line's title at order-creation
    time (always "ru", regardless of the customer's current UI language —
    the store/admin side is RU-only)."""
    row = (
        db.query(ProductTranslation)
        .filter(ProductTranslation.product_id == product_id, ProductTranslation.lang_code == lang)
        .first()
    )
    return row.title if row else ""
