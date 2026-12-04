from app.localization import get_lang, get_product_title, localize_categories, localize_products
from app.models import Category, Product


def test_get_lang_defaults_to_ru_with_no_header():
    assert get_lang(None) == "ru"


def test_get_lang_accepts_ro():
    assert get_lang("ro") == "ro"


def test_get_lang_is_case_insensitive_and_ignores_region():
    assert get_lang("RO-ro") == "ro"


def test_get_lang_falls_back_to_ru_for_unsupported_language():
    assert get_lang("fr") == "ru"


def test_localize_products_empty_list_returns_empty(db_session):
    assert localize_products([], "ru", db_session) == []


def test_localize_products_uses_ru_baseline(db_session, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук")
    product = db_session.get(Product, "p1")
    result = localize_products([product], "ru", db_session)
    assert result[0].title == "Ноутбук"


def test_localize_products_overlays_ro_when_present(db_session, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук", title_ro="Laptop")
    product = db_session.get(Product, "p1")
    result = localize_products([product], "ro", db_session)
    assert result[0].title == "Laptop"


def test_localize_products_falls_back_to_ru_per_field_when_ro_missing(
    db_session, make_category, make_product
):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук", title_ro=None)
    product = db_session.get(Product, "p1")
    result = localize_products([product], "ro", db_session)
    assert result[0].title == "Ноутбук"


def test_localize_categories_overlays_ro(db_session, make_category):
    make_category(id="laptops", title_ru="Ноутбуки", title_ro="Laptopuri")
    category = db_session.get(Category, "laptops")
    result = localize_categories([category], "ro", db_session)
    assert result[0].title == "Laptopuri"


def test_get_product_title_returns_empty_string_when_missing(db_session, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук", title_ro=None)
    assert get_product_title("p1", "ro", db_session) == ""
    assert get_product_title("p1", "ru", db_session) == "Ноутбук"
