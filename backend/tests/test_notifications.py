from unittest.mock import MagicMock

import app.notifications as notifications
from app.models import Order, OrderItem, User


def _make_order_with_item(db_session, make_category, make_product):
    make_category(id="laptops")
    make_product("p1", "laptops", title_ru="Ноутбук", price_lei=1000)
    user = User(
        id="u1", name="Иван", email="ivan@example.com", phone="+37360000001", password_hash="x"
    )
    db_session.add(user)
    order = Order(
        id=1,
        user_id="u1",
        status="PENDING",
        delivery_method="PICKUP",
        delivery_label="Самовывоз",
        payment_method="CASH",
        payment_label="Наличными",
        contact_name="Иван",
        contact_phone="+37360000001",
        total_lei=2000,
    )
    db_session.add(order)
    db_session.commit()
    db_session.add(OrderItem(order_id=order.id, product_id="p1", title="Ноутбук", price_lei=1000, quantity=2))
    db_session.commit()
    db_session.refresh(order)
    return order


def _configure_smtp(monkeypatch):
    monkeypatch.setattr(notifications, "SMTP_HOST", "smtp.example.com")
    monkeypatch.setattr(notifications, "SMTP_PORT", 587)
    monkeypatch.setattr(notifications, "SMTP_USERNAME", "bot@example.com")
    monkeypatch.setattr(notifications, "SMTP_PASSWORD", "hunter2")
    monkeypatch.setattr(notifications, "SMTP_FROM", "bot@example.com")


def test_send_order_notification_skips_when_store_email_unset(
    monkeypatch, db_session, make_category, make_product
):
    order = _make_order_with_item(db_session, make_category, make_product)
    _configure_smtp(monkeypatch)
    monkeypatch.setattr(notifications, "STORE_NOTIFICATION_EMAIL", None)
    smtp_mock = MagicMock()
    monkeypatch.setattr(notifications.smtplib, "SMTP", smtp_mock)

    notifications.send_order_notification(order)

    smtp_mock.assert_not_called()


def test_send_order_notification_skips_when_smtp_not_configured(
    monkeypatch, db_session, make_category, make_product
):
    order = _make_order_with_item(db_session, make_category, make_product)
    monkeypatch.setattr(notifications, "STORE_NOTIFICATION_EMAIL", "store@example.com")
    monkeypatch.setattr(notifications, "SMTP_HOST", None)
    smtp_mock = MagicMock()
    monkeypatch.setattr(notifications.smtplib, "SMTP", smtp_mock)

    notifications.send_order_notification(order)

    smtp_mock.assert_not_called()


def test_send_order_notification_sends_when_fully_configured(
    monkeypatch, db_session, make_category, make_product
):
    order = _make_order_with_item(db_session, make_category, make_product)
    _configure_smtp(monkeypatch)
    monkeypatch.setattr(notifications, "STORE_NOTIFICATION_EMAIL", "store@example.com")

    smtp_instance = MagicMock()
    smtp_instance.__enter__.return_value = smtp_instance
    smtp_mock = MagicMock(return_value=smtp_instance)
    monkeypatch.setattr(notifications.smtplib, "SMTP", smtp_mock)

    notifications.send_order_notification(order)

    smtp_instance.starttls.assert_called_once()
    smtp_instance.login.assert_called_once_with("bot@example.com", "hunter2")
    smtp_instance.send_message.assert_called_once()


def test_send_order_notification_swallows_smtp_exception(
    monkeypatch, db_session, make_category, make_product
):
    order = _make_order_with_item(db_session, make_category, make_product)
    _configure_smtp(monkeypatch)
    monkeypatch.setattr(notifications, "STORE_NOTIFICATION_EMAIL", "store@example.com")

    smtp_mock = MagicMock(side_effect=ConnectionRefusedError("nope"))
    monkeypatch.setattr(notifications.smtplib, "SMTP", smtp_mock)

    notifications.send_order_notification(order)  # must not raise


def test_send_welcome_email_sends_when_configured(monkeypatch, db_session):
    _configure_smtp(monkeypatch)
    user = User(id="u1", name="Иван", email="ivan@example.com", phone="+37360000001", password_hash="x")

    smtp_instance = MagicMock()
    smtp_instance.__enter__.return_value = smtp_instance
    smtp_mock = MagicMock(return_value=smtp_instance)
    monkeypatch.setattr(notifications.smtplib, "SMTP", smtp_mock)

    notifications.send_welcome_email(user)

    smtp_instance.send_message.assert_called_once()


def test_send_welcome_email_skips_when_smtp_not_configured(monkeypatch, db_session):
    monkeypatch.setattr(notifications, "SMTP_HOST", None)
    user = User(id="u1", name="Иван", email="ivan@example.com", phone="+37360000001", password_hash="x")
    smtp_mock = MagicMock()
    monkeypatch.setattr(notifications.smtplib, "SMTP", smtp_mock)

    notifications.send_welcome_email(user)

    smtp_mock.assert_not_called()


def test_item_row_html_escapes_title_and_falls_back_to_placeholder_box(db_session, make_category, make_product):
    order = _make_order_with_item(db_session, make_category, make_product)
    item = order.items[0]
    item.title = "<script>alert(1)</script>"
    images = []
    html = notifications._item_row_html(item, images)
    assert "<script>" not in html
    assert "&lt;script&gt;" in html
    assert images == []


def test_fetch_image_bytes_returns_none_for_missing_file():
    assert notifications._fetch_image_bytes("https://example.com/images/detailed/0/missing.jpg") is None
