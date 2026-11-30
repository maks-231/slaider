"""Catalog-content localization — resolving which language to serve and
overlaying ProductTranslation/CategoryTranslation rows onto the RU-default
Product/Category data. See app/models.py for why there's no RU row in the
translation tables (RU lives on Product/Category directly).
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


def localize_products(products: list[Product], lang: str, db: Session) -> list[ProductOut]:
    if lang == "ru" or not products:
        return [ProductOut.model_validate(p) for p in products]

    translations = {
        t.product_id: t
        for t in db.query(ProductTranslation)
        .filter(
            ProductTranslation.lang_code == lang,
            ProductTranslation.product_id.in_([p.id for p in products]),
        )
        .all()
    }

    result = []
    for product in products:
        out = ProductOut.model_validate(product)
        t = translations.get(product.id)
        if t:
            out = out.model_copy(
                update={
                    "title": t.title or out.title,
                    "description": t.description or out.description,
                    "subcategory": t.subcategory or out.subcategory,
                }
            )
        result.append(out)
    return result


def localize_categories(categories: list[Category], lang: str, db: Session) -> list[CategoryOut]:
    if lang == "ru" or not categories:
        return [CategoryOut.model_validate(c) for c in categories]

    translations = {
        t.category_id: t
        for t in db.query(CategoryTranslation)
        .filter(
            CategoryTranslation.lang_code == lang,
            CategoryTranslation.category_id.in_([c.id for c in categories]),
        )
        .all()
    }

    result = []
    for category in categories:
        out = CategoryOut.model_validate(category)
        t = translations.get(category.id)
        if t:
            out = out.model_copy(update={"title": t.title or out.title})
        result.append(out)
    return result
