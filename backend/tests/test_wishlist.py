def test_get_wishlist_requires_auth(client):
    resp = client.get("/api/wishlist")
    assert resp.status_code == 401


def test_wishlist_starts_empty(auth_client):
    client, _ = auth_client()
    assert client.get("/api/wishlist").json() == []


def test_add_to_wishlist(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    resp = client.post("/api/wishlist/p1")
    assert resp.status_code == 204
    assert [p["id"] for p in client.get("/api/wishlist").json()] == ["p1"]


def test_add_to_wishlist_twice_is_idempotent(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    client.post("/api/wishlist/p1")
    resp = client.post("/api/wishlist/p1")
    assert resp.status_code == 204
    assert [p["id"] for p in client.get("/api/wishlist").json()] == ["p1"]


def test_add_to_wishlist_404_for_unknown_product(auth_client):
    client, _ = auth_client()
    resp = client.post("/api/wishlist/does-not-exist")
    assert resp.status_code == 404


def test_remove_from_wishlist(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    client.post("/api/wishlist/p1")
    resp = client.delete("/api/wishlist/p1")
    assert resp.status_code == 204
    assert client.get("/api/wishlist").json() == []


def test_remove_from_wishlist_nonexistent_item_is_a_noop(auth_client, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    resp = client.delete("/api/wishlist/p1")
    assert resp.status_code == 204


def test_wishlist_includes_discontinued_products(auth_client, make_category, make_product, db_session):
    from app.models import Product

    make_category(id="laptops")
    make_product("p1", "laptops")
    client, _ = auth_client()
    client.post("/api/wishlist/p1")

    db_session.query(Product).filter(Product.id == "p1").update({"is_active": False})
    db_session.commit()

    ids = [p["id"] for p in client.get("/api/wishlist").json()]
    assert ids == ["p1"]


def test_wishlist_is_scoped_per_user(client, register_user, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops")

    token_a = register_user(email="a@example.com", phone="+37360000021").json()["access_token"]
    token_b = register_user(email="b@example.com", phone="+37360000022").json()["access_token"]

    client.post("/api/wishlist/p1", headers={"Authorization": f"Bearer {token_a}"})
    resp_b = client.get("/api/wishlist", headers={"Authorization": f"Bearer {token_b}"})
    assert resp_b.json() == []
