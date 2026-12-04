def test_get_cart_requires_auth(client):
    resp = client.get("/api/cart")
    assert resp.status_code == 401


def test_get_cart_starts_empty(auth_client):
    client, _ = auth_client()
    resp = client.get("/api/cart")
    assert resp.status_code == 200
    assert resp.json() == []


def test_set_quantity_adds_item(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    resp = client.put("/api/cart/p1", json={"quantity": 2})
    assert resp.status_code == 200
    assert resp.json() == [{"product_id": "p1", "quantity": 2}]


def test_set_quantity_updates_existing_item(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    client.put("/api/cart/p1", json={"quantity": 2})
    resp = client.put("/api/cart/p1", json={"quantity": 5})
    assert resp.json() == [{"product_id": "p1", "quantity": 5}]


def test_set_quantity_zero_removes_item(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    client.put("/api/cart/p1", json={"quantity": 2})
    resp = client.put("/api/cart/p1", json={"quantity": 0})
    assert resp.json() == []


def test_set_quantity_negative_removes_item(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    client.put("/api/cart/p1", json={"quantity": 2})
    resp = client.put("/api/cart/p1", json={"quantity": -1})
    assert resp.json() == []


def test_set_quantity_zero_on_nonexistent_item_is_a_noop(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    resp = client.put("/api/cart/p1", json={"quantity": 0})
    assert resp.status_code == 200
    assert resp.json() == []


def test_set_quantity_404_for_unknown_product(auth_client):
    client, _ = auth_client()
    resp = client.put("/api/cart/does-not-exist", json={"quantity": 1})
    assert resp.status_code == 404


def test_clear_cart_empties_it(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    client.put("/api/cart/p1", json={"quantity": 2})
    resp = client.delete("/api/cart")
    assert resp.status_code == 204
    assert client.get("/api/cart").json() == []


def test_cart_is_scoped_per_user(client, register_user, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")

    token_a = register_user(email="a@example.com", phone="+37360000011").json()["access_token"]
    token_b = register_user(email="b@example.com", phone="+37360000012").json()["access_token"]

    client.put(
        "/api/cart/p1", json={"quantity": 3}, headers={"Authorization": f"Bearer {token_a}"}
    )
    resp_b = client.get("/api/cart", headers={"Authorization": f"Bearer {token_b}"})
    assert resp_b.json() == []
