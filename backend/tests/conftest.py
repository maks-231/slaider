import os
import tempfile

os.environ.setdefault("JWT_SECRET_KEY", "test-secret-key")
os.environ.setdefault("ADMIN_PASSWORD", "test-admin-password")
os.environ.setdefault("CSCART_IMAGES_DIR", tempfile.mkdtemp(prefix="slaider-test-images-"))

from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker

import app.db as db_module

_db_fd, _db_path = tempfile.mkstemp(suffix=".db", prefix="slaider-test-")
os.close(_db_fd)
test_engine = create_engine(f"sqlite:///{_db_path}", connect_args={"check_same_thread": False})
TestSessionLocal = sessionmaker(bind=test_engine, autoflush=False, autocommit=False)
db_module.engine = test_engine
db_module.SessionLocal = TestSessionLocal

import pytest
from fastapi.testclient import TestClient

from app.main import app as fastapi_app
from app.models import Base, Category, CategoryTranslation, Product, ProductTranslation
from app.rate_limit import _reset_for_tests as _reset_rate_limits


@pytest.fixture(autouse=True)
def reset_db():
    Base.metadata.drop_all(bind=test_engine)
    Base.metadata.create_all(bind=test_engine)
    yield


@pytest.fixture(autouse=True)
def reset_rate_limits():
    _reset_rate_limits()
    yield


@pytest.fixture
def client():
    return TestClient(fastapi_app)


@pytest.fixture
def db_session():
    session = TestSessionLocal()
    try:
        yield session
    finally:
        session.close()


@pytest.fixture
def make_category(db_session):
    def _make(id="cat1", icon="LAPTOPS", title_ru="Ноутбуки", title_ro=None):
        db_session.add(Category(id=id, icon=icon))
        db_session.add(CategoryTranslation(category_id=id, lang_code="ru", title=title_ru))
        if title_ro:
            db_session.add(CategoryTranslation(category_id=id, lang_code="ro", title=title_ro))
        db_session.commit()
        return id

    return _make


@pytest.fixture
def make_product(db_session):
    def _make(
        id,
        category_id,
        price_lei=100,
        brand=None,
        availability="IN_STOCK",
        stock_quantity=5,
        image_url=None,
        is_active=True,
        title_ru="Товар",
        title_ro=None,
        description_ru=None,
        description_ro=None,
        subcategory_ru=None,
        subcategory_ro=None,
    ):
        db_session.add(
            Product(
                id=id,
                category_id=category_id,
                brand=brand,
                price_lei=price_lei,
                availability=availability,
                stock_quantity=stock_quantity,
                image_url=image_url,
                is_active=is_active,
            )
        )
        db_session.add(
            ProductTranslation(
                product_id=id,
                lang_code="ru",
                title=title_ru,
                description=description_ru,
                subcategory=subcategory_ru,
            )
        )
        if title_ro:
            db_session.add(
                ProductTranslation(
                    product_id=id,
                    lang_code="ro",
                    title=title_ro,
                    description=description_ro,
                    subcategory=subcategory_ro,
                )
            )
        db_session.commit()
        return id

    return _make


@pytest.fixture
def register_user(client):
    def _register(
        email="user@example.com",
        phone="+37360000001",
        password="password123",
        name="Test User",
    ):
        return client.post(
            "/api/auth/register",
            json={"name": name, "email": email, "phone": phone, "password": password},
        )

    return _register


@pytest.fixture
def auth_client(client, register_user):
    def _auth(email="user@example.com", phone="+37360000001", password="password123", name="Test User"):
        resp = register_user(email=email, phone=phone, password=password, name=name)
        token = resp.json()["access_token"]
        client.headers.update({"Authorization": f"Bearer {token}"})
        return client, token

    return _auth


@pytest.fixture
def admin_client(client):
    client.post("/admin/login", data={"password": os.environ["ADMIN_PASSWORD"]})
    return client
