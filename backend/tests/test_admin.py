from unittest.mock import MagicMock

from fastapi.testclient import TestClient

import app.admin as admin
from app.main import app as fastapi_app


def _create_order(client, make_category, make_product, register_user, **overrides):
    make_category(id="laptops")
    make_product("p1", "laptops", price_lei=1000)
    token = register_user(email="buyer@example.com", phone="+37360000051").json()["access_token"]
    payload = {
        "delivery_method": "PICKUP",
        "delivery_label": "Самовывоз",
        "payment_method": "CASH",
        "payment_label": "Наличными",
        "contact_name": "Покупатель",
        "contact_phone": "+37360000051",
        "items": [{"product_id": "p1", "quantity": 1}],
    }
    payload.update(overrides)
    resp = client.post("/api/orders", json=payload, headers={"Authorization": f"Bearer {token}"})
    return resp.json()


def test_login_page_renders(client):
    resp = client.get("/admin/login")
    assert resp.status_code == 200
    assert "Пароль" in resp.text


def test_login_wrong_password_redirects_with_error(client):
    resp = client.post("/admin/login", data={"password": "wrong"}, follow_redirects=False)
    assert resp.status_code == 303
    assert "error=1" in resp.headers["location"]


def test_login_correct_password_sets_cookie_and_redirects(client):
    resp = client.post(
        "/admin/login", data={"password": "test-admin-password"}, follow_redirects=False
    )
    assert resp.status_code == 303
    assert resp.headers["location"] == "/admin/orders"
    assert "admin_session" in resp.cookies


def test_login_rate_limited_after_too_many_wrong_attempts(client):
    for _ in range(5):
        resp = client.post("/admin/login", data={"password": "wrong"}, follow_redirects=False)
        assert resp.status_code == 303
        assert "error=1" in resp.headers["location"]

    resp = client.post(
        "/admin/login", data={"password": "test-admin-password"}, follow_redirects=False
    )
    assert resp.status_code == 429


def test_login_cookie_not_secure_over_plain_http(client):
    resp = client.post(
        "/admin/login", data={"password": "test-admin-password"}, follow_redirects=False
    )
    assert "secure" not in resp.headers["set-cookie"].lower()


def test_login_cookie_secure_over_https():
    https_client = TestClient(fastapi_app, base_url="https://testserver")
    resp = https_client.post(
        "/admin/login", data={"password": "test-admin-password"}, follow_redirects=False
    )
    assert "secure" in resp.headers["set-cookie"].lower()


def test_orders_page_redirects_to_login_when_unauthenticated(client):
    resp = client.get("/admin/orders", follow_redirects=False)
    assert resp.status_code == 303
    assert resp.headers["location"] == "/admin/login"


def test_orders_page_accessible_after_login(admin_client):
    resp = admin_client.get("/admin/orders")
    assert resp.status_code == 200


def test_orders_page_filters_by_client_name(admin_client, make_category, make_product, register_user):
    order = _create_order(admin_client, make_category, make_product, register_user)
    resp = admin_client.get("/admin/orders", params={"q_client": "Покупатель"})
    assert f"№{order['id']}" in resp.text

    resp2 = admin_client.get("/admin/orders", params={"q_client": "Никтотакой"})
    assert "Ничего не найдено" in resp2.text


def test_orders_page_shows_no_results_message_when_empty(admin_client):
    resp = admin_client.get("/admin/orders")
    assert "Ничего не найдено" in resp.text


def test_update_status_changes_status_and_logs(
    monkeypatch, admin_client, make_category, make_product, register_user, db_session
):
    from app.models import Order, OrderStatusLog

    order = _create_order(admin_client, make_category, make_product, register_user)

    email_mock = MagicMock()
    monkeypatch.setattr(admin, "send_order_status_update_email", email_mock)

    resp = admin_client.post(
        f"/admin/orders/{order['id']}/status", data={"status": "DELIVERED"}, follow_redirects=False
    )
    assert resp.status_code == 303

    db_order = db_session.get(Order, order["id"])
    assert db_order.status == "DELIVERED"
    email_mock.assert_called_once()

    logs = db_session.query(OrderStatusLog).filter(OrderStatusLog.order_id == order["id"]).all()
    assert any(log.status == "DELIVERED" for log in logs)


def test_update_status_same_status_is_a_noop_and_skips_email(
    monkeypatch, admin_client, make_category, make_product, register_user, db_session
):
    from app.models import OrderStatusLog

    order = _create_order(admin_client, make_category, make_product, register_user)

    email_mock = MagicMock()
    monkeypatch.setattr(admin, "send_order_status_update_email", email_mock)

    logs_before = db_session.query(OrderStatusLog).filter(OrderStatusLog.order_id == order["id"]).count()
    admin_client.post(
        f"/admin/orders/{order['id']}/status", data={"status": "PENDING"}, follow_redirects=False
    )
    logs_after = db_session.query(OrderStatusLog).filter(OrderStatusLog.order_id == order["id"]).count()

    email_mock.assert_not_called()
    assert logs_before == logs_after


def test_update_status_rejects_invalid_status_value(
    admin_client, make_category, make_product, register_user, db_session
):
    from app.models import Order

    order = _create_order(admin_client, make_category, make_product, register_user)
    admin_client.post(
        f"/admin/orders/{order['id']}/status", data={"status": "NOT_A_REAL_STATUS"}, follow_redirects=False
    )
    db_order = db_session.get(Order, order["id"])
    assert db_order.status == "PENDING"


def test_update_status_requires_admin_session(client, make_category, make_product, register_user):
    order = _create_order(client, make_category, make_product, register_user)
    resp = client.post(
        f"/admin/orders/{order['id']}/status", data={"status": "DELIVERED"}, follow_redirects=False
    )
    assert resp.status_code == 303
    assert resp.headers["location"] == "/admin/login"


def test_toggle_user_active_revokes_token_immediately(admin_client, register_user):
    resp = register_user(email="togglee@example.com", phone="+37360000061")
    token = resp.json()["access_token"]

    me = admin_client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    user_id = me.json()["id"]

    admin_client.post(f"/admin/users/{user_id}/toggle-active", follow_redirects=False)

    resp2 = admin_client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert resp2.status_code == 401
