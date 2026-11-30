from datetime import datetime, timezone

from sqlalchemy import Boolean, DateTime, ForeignKey, Integer, String, Text
from sqlalchemy.orm import DeclarativeBase, Mapped, mapped_column, relationship


class Base(DeclarativeBase):
    pass


class Category(Base):
    __tablename__ = "categories"

    id: Mapped[str] = mapped_column(String, primary_key=True)
    title: Mapped[str] = mapped_column(String)
    icon: Mapped[str] = mapped_column(String)

    products: Mapped[list["Product"]] = relationship(back_populates="category")


class Product(Base):
    __tablename__ = "products"

    id: Mapped[str] = mapped_column(String, primary_key=True)  # CS-Cart product id (sku)
    category_id: Mapped[str] = mapped_column(ForeignKey("categories.id"))
    brand: Mapped[str | None] = mapped_column(String, nullable=True)
    # The real CS-Cart leaf category's title (e.g. "Жесткие диски", "Мониторы"
    # for a product in app category "components") — added 2026-11-20 so a
    # broad, heterogeneous app category (e.g. "Комплектующие" mixing RAM,
    # monitors, HDDs, GPUs) can be narrowed down, the same way the brand
    # filter already narrows laptops. Unlike brand (regex-guessed from the
    # title), this is read directly from cscart_products_categories — no
    # guessing involved.
    subcategory: Mapped[str | None] = mapped_column(String, nullable=True)
    title: Mapped[str] = mapped_column(String)
    price_lei: Mapped[int | None] = mapped_column(Integer, nullable=True)
    availability: Mapped[str] = mapped_column(String)  # "IN_STOCK" | "ON_ORDER"
    stock_quantity: Mapped[int | None] = mapped_column(Integer, nullable=True)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)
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
    """Per-language override of a product's text fields. RU stays the
    default, living directly on Product (above) — this table only ever
    holds the *other* languages (currently just "ro"), not a duplicate RU
    copy. Composite PK, same shape as WishlistItem/CartItem below."""

    __tablename__ = "product_translations"

    product_id: Mapped[str] = mapped_column(ForeignKey("products.id"), primary_key=True)
    lang_code: Mapped[str] = mapped_column(String, primary_key=True)
    title: Mapped[str] = mapped_column(String)
    description: Mapped[str | None] = mapped_column(Text, nullable=True)
    subcategory: Mapped[str | None] = mapped_column(String, nullable=True)


class CategoryTranslation(Base):
    """Same idea as ProductTranslation, for the app's own curated category
    titles (CATEGORY_MAP in config.py) — RU stays on Category.title, this
    only holds non-RU overrides."""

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
