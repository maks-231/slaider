import pytest
from pydantic import ValidationError

from app.schemas import OrderCreateRequest, ProductOut, RegisterRequest


def test_register_request_requires_all_fields():
    with pytest.raises(ValidationError):
        RegisterRequest(name="X", email="x@example.com")


def test_order_create_request_requires_items_field():
    with pytest.raises(ValidationError):
        OrderCreateRequest(
            delivery_method="PICKUP",
            delivery_label="Самовывоз",
            payment_method="CASH",
            payment_label="Наличными",
            contact_name="X",
            contact_phone="+37360000001",
        )


def test_order_create_request_allows_empty_items_list_at_schema_level():
    # Pydantic alone allows an empty list; main.py's route is what rejects it
    # with a 400 (see test_orders.py::test_create_order_rejects_empty_items).
    req = OrderCreateRequest(
        delivery_method="PICKUP",
        delivery_label="Самовывоз",
        payment_method="CASH",
        payment_label="Наличными",
        contact_name="X",
        contact_phone="+37360000001",
        items=[],
    )
    assert req.items == []


def test_order_create_request_defaults_optional_address_fields():
    req = OrderCreateRequest(
        delivery_method="COURIER",
        delivery_label="Курьер",
        payment_method="CASH",
        payment_label="Наличными",
        contact_name="X",
        contact_phone="+37360000001",
        items=[{"product_id": "p1", "quantity": 1}],
    )
    assert req.delivery_address is None
    assert req.clarify_address_with_operator is False


def test_product_out_allows_nullable_price_and_image():
    product = ProductOut(
        id="p1",
        category_id="laptops",
        brand=None,
        subcategory=None,
        title="Ноутбук",
        price_lei=None,
        availability="ON_ORDER",
        stock_quantity=None,
        description=None,
        image_url=None,
    )
    assert product.price_lei is None
    assert product.image_url is None
