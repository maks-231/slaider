def test_list_categories_defaults_to_russian(client, make_category):
    make_category(id="laptops", title_ru="Ноутбуки", title_ro="Laptopuri")
    resp = client.get("/api/categories")
    assert resp.status_code == 200
    assert resp.json() == [{"id": "laptops", "title": "Ноутбуки", "icon": "LAPTOPS"}]


def test_list_categories_honors_accept_language_ro(client, make_category):
    make_category(id="laptops", title_ru="Ноутбуки", title_ro="Laptopuri")
    resp = client.get("/api/categories", headers={"Accept-Language": "ro"})
    assert resp.json()[0]["title"] == "Laptopuri"


def test_list_categories_falls_back_to_russian_when_translation_missing(client, make_category):
    make_category(id="laptops", title_ru="Ноутбуки", title_ro=None)
    resp = client.get("/api/categories", headers={"Accept-Language": "ro"})
    assert resp.json()[0]["title"] == "Ноутбуки"


def test_list_categories_unsupported_language_falls_back_to_russian(client, make_category):
    make_category(id="laptops", title_ru="Ноутбуки", title_ro="Laptopuri")
    resp = client.get("/api/categories", headers={"Accept-Language": "fr"})
    assert resp.json()[0]["title"] == "Ноутбуки"


def test_category_products_only_returns_active(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", is_active=True)
    make_product("p2", "laptops", is_active=False)
    resp = client.get("/api/categories/laptops/products")
    ids = [p["id"] for p in resp.json()]
    assert ids == ["p1"]


def test_category_products_404_for_unknown_category(client):
    resp = client.get("/api/categories/does-not-exist/products")
    assert resp.status_code == 404


def test_category_products_filters_by_brand(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", brand="Asus")
    make_product("p2", "laptops", brand="Dell")
    resp = client.get("/api/categories/laptops/products", params={"brand": "Asus"})
    ids = [p["id"] for p in resp.json()]
    assert ids == ["p1"]


def test_category_products_filters_by_subcategory_ru(client, make_category, make_product):
    make_category(id="components")
    make_product("p1", "components", subcategory_ru="Мониторы")
    make_product("p2", "components", subcategory_ru="Видеокарты")
    resp = client.get("/api/categories/components/products", params={"subcategory": "Мониторы"})
    ids = [p["id"] for p in resp.json()]
    assert ids == ["p1"]


def test_category_products_filters_by_subcategory_ro(client, make_category, make_product):
    make_category(id="components")
    make_product(
        "p1", "components", title_ro="Monitor", subcategory_ru="Мониторы", subcategory_ro="Monitoare"
    )
    make_product(
        "p2", "components", title_ro="Placa video", subcategory_ru="Видеокарты", subcategory_ro="Placi video"
    )
    resp = client.get(
        "/api/categories/components/products",
        params={"subcategory": "Monitoare"},
        headers={"Accept-Language": "ro"},
    )
    ids = [p["id"] for p in resp.json()]
    assert ids == ["p1"]


def test_get_product_returns_localized_fields(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук", title_ro="Laptop", price_lei=5000)
    resp = client.get("/api/products/p1", headers={"Accept-Language": "ro"})
    assert resp.status_code == 200
    body = resp.json()
    assert body["title"] == "Laptop"
    assert body["price_lei"] == 5000


def test_get_product_404_for_unknown_id(client):
    resp = client.get("/api/products/does-not-exist")
    assert resp.status_code == 404


def test_related_products_excludes_self_and_inactive(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    make_product("p2", "laptops")
    make_product("p3", "laptops", is_active=False)
    resp = client.get("/api/products/p1/related")
    ids = {p["id"] for p in resp.json()}
    assert ids == {"p2"}


def test_related_products_404_for_unknown_product(client):
    resp = client.get("/api/products/does-not-exist/related")
    assert resp.status_code == 404


def test_search_matches_russian_title(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Игровой ноутбук Asus")
    make_product("p2", "laptops", title_ru="Монитор AOC")
    resp = client.get("/api/search", params={"q": "ноутбук"})
    ids = [p["id"] for p in resp.json()]
    assert ids == ["p1"]


def test_search_excludes_inactive_products(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук Acer", is_active=False)
    resp = client.get("/api/search", params={"q": "ноутбук"})
    assert resp.json() == []


def test_search_in_romanian_also_matches_russian_title(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук Acer", title_ro="Laptop Acer")
    make_product("p2", "laptops", title_ru="Наушники JBL", title_ro=None)
    resp = client.get("/api/search", params={"q": "Laptop"}, headers={"Accept-Language": "ro"})
    ids = [p["id"] for p in resp.json()]
    assert ids == ["p1"]


def test_search_in_russian_does_not_match_romanian_only_title(client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук Acer", title_ro="Laptop Acer")
    resp = client.get("/api/search", params={"q": "Laptop"})
    assert resp.json() == []
