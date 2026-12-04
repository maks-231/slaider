def _order_payload(items, **overrides):
    payload = {
        "delivery_method": "PICKUP",
        "delivery_label": "Самовывоз",
        "payment_method": "CASH",
        "payment_label": "Наличными",
        "contact_name": "Иван Иванов",
        "contact_phone": "+37360000001",
        "items": items,
    }
    payload.update(overrides)
    return payload


def test_create_order_requires_auth(client):
    resp = client.post("/api/orders", json=_order_payload([{"product_id": "p1", "quantity": 1}]))
    assert resp.status_code == 401


def test_create_order_rejects_empty_items(auth_client):
    client, _ = auth_client()
    resp = client.post("/api/orders", json=_order_payload([]))
    assert resp.status_code == 400


def test_create_order_404_for_unknown_product(auth_client):
    client, _ = auth_client()
    resp = client.post(
        "/api/orders", json=_order_payload([{"product_id": "does-not-exist", "quantity": 1}])
    )
    assert resp.status_code == 404


def test_create_order_snapshots_server_side_price_ignoring_catalog_changes_later(
    auth_client, make_category, make_product, db_session
):
    from app.models import Product

    make_category(id="laptops")
    make_product("p1", "laptops", price_lei=1000, title_ru="Ноутбук")
    client, _ = auth_client()

    resp = client.post(
        "/api/orders", json=_order_payload([{"product_id": "p1", "quantity": 2}])
    )
    assert resp.status_code == 200
    body = resp.json()
    assert body["total_lei"] == 2000
    assert body["items"] == [
        {"product_id": "p1", "title": "Ноутбук", "price_lei": 1000, "quantity": 2}
    ]

    db_session.query(Product).filter(Product.id == "p1").update({"price_lei": 50})
    db_session.commit()

    resp2 = client.get(f"/api/orders/{body['id']}")
    assert resp2.json()["total_lei"] == 2000


def test_create_order_snapshot_title_is_always_russian(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук", title_ro="Laptop")
    client, _ = auth_client()
    resp = client.post(
        "/api/orders",
        json=_order_payload([{"product_id": "p1", "quantity": 1}]),
        headers={"Accept-Language": "ro"},
    )
    assert resp.json()["items"][0]["title"] == "Ноутбук"


def test_create_order_carries_optional_delivery_address_fields(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    resp = client.post(
        "/api/orders",
        json=_order_payload(
            [{"product_id": "p1", "quantity": 1}],
            delivery_address="ул. Пушкина 1",
            clarify_address_with_operator=True,
        ),
    )
    body = resp.json()
    assert body["delivery_address"] == "ул. Пушкина 1"
    assert body["clarify_address_with_operator"] is True


def test_create_order_delivery_address_defaults_to_none(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    resp = client.post("/api/orders", json=_order_payload([{"product_id": "p1", "quantity": 1}]))
    body = resp.json()
    assert body["delivery_address"] is None
    assert body["clarify_address_with_operator"] is False


def test_list_orders_only_returns_own_orders(client, register_user, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")

    token_a = register_user(email="a@example.com", phone="+37360000031").json()["access_token"]
    token_b = register_user(email="b@example.com", phone="+37360000032").json()["access_token"]

    client.post(
        "/api/orders",
        json=_order_payload([{"product_id": "p1", "quantity": 1}]),
        headers={"Authorization": f"Bearer {token_a}"},
    )
    resp_b = client.get("/api/orders", headers={"Authorization": f"Bearer {token_b}"})
    assert resp_b.json() == []


def test_get_order_404_for_someone_elses_order(client, register_user, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")

    token_a = register_user(email="a@example.com", phone="+37360000041").json()["access_token"]
    token_b = register_user(email="b@example.com", phone="+37360000042").json()["access_token"]

    created = client.post(
        "/api/orders",
        json=_order_payload([{"product_id": "p1", "quantity": 1}]),
        headers={"Authorization": f"Bearer {token_a}"},
    ).json()

    resp = client.get(
        f"/api/orders/{created['id']}", headers={"Authorization": f"Bearer {token_b}"}
    )
    assert resp.status_code == 404


def test_get_order_404_for_unknown_id(auth_client):
    client, _ = auth_client()
    resp = client.get("/api/orders/999999")
    assert resp.status_code == 404


def test_new_order_starts_pending(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    resp = client.post("/api/orders", json=_order_payload([{"product_id": "p1", "quantity": 1}]))
    assert resp.json()["status"] == "PENDING"
