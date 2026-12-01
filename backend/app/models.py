from datetime import datetime, timezone

from sqlalchemy import Boolean, DateTime, ForeignKey, Integer, String, Text
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column, relationship


class Base(DeclarativeBase):
    pass


class Category(Base):
    """Holds only language-independent fields — title lives exclusively in
    CategoryTranslation (below), for every language including "ru", same
    shape as CS-Cart's own categories/category_descriptions split. See
    CategoryTranslation's docstring for why there's no title column here."""

    __tablename__ = "categories"

    id: Mapped[str] = mapped_column(String, primary_key=True)
    icon: Mapped[str] = mapped_column(String)

    products: Mapped[list["Product"]] = relationship(back_populates="category")


class Product(Base):
    """Holds only language-independent fields — title/description/
    subcategory live exclusively in ProductTranslation (below), for every
    language including "ru". See ProductTranslation's docstring."""

    __tablename__ = "products"

    id: Mapped[str] = mapped_column(String, primary_key=True)  # CS-Cart product id (sku)
    category_id: Mapped[str] = mapped_column(ForeignKey("categories.id"))
    brand: Mapped[str | None] = mapped_column(String, nullable=True)
    price_lei: Mapped[int | None] = mapped_column(Integer, nullable=True)
    availability: Mapped[str] = mapped_column(String)  # "IN_STOCK" | "ON_ORDER"
    stock_quantity: Mapped[int | None] = mapped_column(Integer, nullable=True)
    image_url: Mapped[str | None] = mapped_column(String, nullable=True)
    # False when the product disappeared from a sync run (removed/disabled at
    # the source) — kept, not deleted, since WishlistItem/OrderItem reference
    # products by id and past orders must keep resolving.
    is_active: Mapped[bool] = mapped_column(Boolean, default=True)
    scraped_at: Mapped[datetime] = mapped_column(
        DateTime, default=lambda: datetime.now(timezone.utc)
    )

    category: Mapped[Category] = relationship(back_populates="products")


class ProductTranslation(Base):
    """A product's text fields, one row per language — including "ru".
    There is deliberately no title/description/subcategory on Product
    itself (above): every language, "ru" included, is resolved the same
    way, by (product_id, lang_code), mirroring CS-Cart's own
    products/product_descriptions split (cscart_product_descriptions has a
    "ru" row for every product too). This replaced an earlier design where
    "ru" lived directly on Product and this table only held "ro" overrides
    — that split caused real confusion (a `COUNT(*) WHERE lang_code='ru'`
    against this table read as "0 Russian rows exist" when Russian data was
    actually fine, just stored elsewhere) and was reverted 2026-12-01.
    Composite PK, same shape as WishlistItem/CartItem below."""

    __tablename__ = "product_translations"

    product_id: Mapped[str] = mapped_column(ForeignKey("products.id"), primary_key=True)
    lang_code: Mapped[str] = mapped_column(String, primary_key=True)
    title: Mapped[str] = mapped_column(String)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)
    subcategory: Mapped[str | None] = mapped_column(String, nullable=True)


class CategoryTranslation(Base):
    """Same idea as ProductTranslation, for the app's own curated category
    titles (CATEGORY_MAP in config.py) — one row per language, "ru"
    included, nothing on Category itself."""

    __tablename__ = "category_translations"

    category_id: Mapped[str] = mapped_column(ForeignKey("categories.id"), primary_key=True)
    lang_code: Mapped[str] = mapped_column(String, primary_key=True)
    title: Mapped[str] = mapped_column(String)


class User(Base):
    __tablename__ = "users"

    id: Mapped[str] = mapped_column(String, primary_key=True)  # uuid4().hex
    name: Mapped[str] = mapped_column(String)
    email: Mapped[str] = mapped_column(String, unique=True, index=True)
    phone: Mapped[str] = mapped_column(String, unique=True, index=True)
    password_hash: Mapped[str] = mapped_column(String)
    # Soft-delete, same convention as Product.is_active — WishlistItem/Order
    # reference a user by id, so deactivating must not remove the row.
    is_active: Mapped[bool] = mapped_column(Boolean, default=True)
    # Firebase Cloud Messaging registration token for push notifications
    # (Phase 4, order-status pushes). One device per user for now — a new
    # login/token overwrites the old one, no multi-device fan-out yet.
    fcm_token: Mapped[str | None] = mapped_column(String, nullable=True)
    created_at: Mapped[datetime] = mapped_column(
        DateTime, default=lambda: datetime.now(timezone.utc)
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime,
        default=lambda: datetime.now(timezone.utc),
        onupdate=lambda: datetime.now(timezone.utc),
    )


class WishlistItem(Base):
    __tablename__ = "wishlist_items"

    user_id: Mapped[str] = mapped_column(ForeignKey("users.id"), primary_key=True)
    product_id: Mapped[str] = mapped_column(ForeignKey("products.id"), primary_key=True)
    added_at: Mapped[datetime] = mapped_column(
        DateTime, default=lambda: datetime.now(timezone.utc)
    )


class CartItem(Base):
    __tablename__ = "cart_items"

    user_id: Mapped[str] = mapped_column(ForeignKey("users.id"), primary_key=True)
    product_id: Mapped[str] = mapped_column(ForeignKey("products.id"), primary_key=True)
    quantity: Mapped[int] = mapped_column(Integer)
    created_at: Mapped[datetime] = mapped_column(
        DateTime, default=lambda: datetime.now(timezone.utc)
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime,
        default=lambda: datetime.now(timezone.utc),
        onupdate=lambda: datetime.now(timezone.utc),
    )


class Order(Base):
    __tablename__ = "orders"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    user_id: Mapped[str] = mapped_column(ForeignKey("users.id"))
    status: Mapped[str] = mapped_column(String, default="PENDING")
    delivery_method: Mapped[str] = mapped_column(String)
    delivery_label: Mapped[str] = mapped_column(String)
    payment_method: Mapped[str] = mapped_column(String)
    payment_label: Mapped[str] = mapped_column(String)
    contact_name: Mapped[str] = mapped_column(String)
    contact_phone: Mapped[str] = mapped_column(String)
    # Optional — the Figma checkout flow never had a street-address input
    # (self-pickup has a fixed address, delivery details were meant to be
    # worked out by phone). Kept optional rather than required so a customer
    # who'd rather just tick "clarify with operator" isn't blocked.
    delivery_address: Mapped[str | None] = mapped_column(String, nullable=True)
    clarify_address_with_operator: Mapped[bool] = mapped_column(Boolean, default=False)
    total_lei: Mapped[int] = mapped_column(Integer)
    created_at: Mapped[datetime] = mapped_column(
        DateTime, default=lambda: datetime.now(timezone.utc)
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime,
        default=lambda: datetime.now(timezone.utc),
        onupdate=lambda: datetime.now(timezone.utc),
    )

    items: Mapped[list["OrderItem"]] = relationship(back_populates="order")


class OrderStatusLog(Base):
    """Append-only history of status changes for an order — one row per
    change, including the initial PENDING row written at order creation.
    Order.status/updated_at only ever holds the *current* value, so without
    this table an order that goes PENDING -> DELIVERED -> CANCELLED (e.g. an
    admin correcting a mistake) would leave no trace of the DELIVERED step
    ever having happened. Read-only from the admin's perspective (see
    admin.py's /admin/logs) — nothing ever updates or deletes a row here."""

    __tablename__ = "order_status_logs"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    order_id: Mapped[int] = mapped_column(ForeignKey("orders.id"))
    status: Mapped[str] = mapped_column(String)
    created_at: Mapped[datetime] = mapped_column(
        DateTime, default=lambda: datetime.now(timezone.utc)
    )

    order: Mapped["Order"] = relationship()


class OrderItem(Base):
    __tablename__ = "order_items"

    id: Mapped[int] = mapped_column(Integer, primary_key=True, autoincrement=True)
    order_id: Mapped[int] = mapped_column(ForeignKey("orders.id"))
    product_id: Mapped[str] = mapped_column(ForeignKey("products.id"))
    # Snapshotted at order time — the catalog's title/price can change on the
    # next scrape, but a past order should keep showing what was actually ordered.
    title: Mapped[str] = mapped_column(String)
    price_lei: Mapped[int] = mapped_column(Integer)
    quantity: Mapped[int] = mapped_column(Integer)
    created_at: Mapped[datetime] = mapped_column(
        DateTime, default=lambda: datetime.now(timezone.utc)
    )
    updated_at: Mapped[datetime] = mapped_column(
        DateTime,
        default=lambda: datetime.now(timezone.utc),
        onupdate=lambda: datetime.now(timezone.utc),
    )

    order: Mapped[Order] = relationship(back_populates="items")
    # Not snapshotted (unlike title/price_lei) — a product's photo changing
    # later is fine to reflect in old order emails, and products are only
    # ever soft-deleted (see Product.is_active), so this always resolves.
    product: Mapped["Product"] = relationship()
