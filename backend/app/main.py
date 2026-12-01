import uuid

from fastapi import Depends, FastAPI, HTTPException
from fastapi.staticfiles import StaticFiles
from sqlalchemy import text
from sqlalchemy.exc import OperationalError
from sqlalchemy.orm import Session

from app.admin import router as admin_router
from app.config import CSCART_IMAGES_DIR
from app.db import SessionLocal, engine, get_db
from app.localization import get_lang, get_product_title, localize_categories, localize_products
from app.models import (
    Base,
    CartItem,
    Category,
    Order,
    OrderItem,
    OrderStatusLog,
    Product,
    ProductTranslation,
    User,
    WishlistItem,
)
from app.notifications import send_order_notification, send_order_received_email, send_welcome_email
from app.schemas import (
    CartItemOut,
    CartSetQuantityRequest,
    CategoryOut,
    FcmTokenRequest,
    LoginRequest,
    OrderCreateRequest,
    OrderOut,
    ProductOut,
    ProfileUpdateRequest,
    RegisterRequest,
    TokenResponse,
    UserOut,
)
from app.security import create_access_token, get_current_user, hash_password, verify_password

app = FastAPI(title="Slaider catalog proxy", version="0.1.0")
app.include_router(admin_router)

# Serves product images straight off disk (CSCART_IMAGES_DIR, the CS-Cart
# "detailed" folder on this same machine) instead of relying on the separate
# docker test copy's web server — removes that dependency for both the
# Android app (image_url) and order emails. Path shape ("/images/detailed/0/
# <file>") matches what sync/queries.py already builds against
# CSCART_PUBLIC_BASE_URL, so no URL-building code needed changing.
app.mount("/images/detailed", StaticFiles(directory=CSCART_IMAGES_DIR), name="product_images")

# Users table doesn't depend on the scraper having run — make sure it exists
# on startup regardless (catalog tables are still created by scraper/run.py).
Base.metadata.create_all(bind=engine)


def _ensure_order_address_columns() -> None:
    # Same pattern as app/sync/run.py's _ensure_is_active_column — SQLite has
    # no "ADD COLUMN IF NOT EXISTS", so just try and swallow the error on an
    # existing orders table that already has the column.
    db = SessionLocal()
    try:
        for ddl in (
            "ALTER TABLE orders ADD COLUMN delivery_address VARCHAR",
            "ALTER TABLE orders ADD COLUMN clarify_address_with_operator BOOLEAN DEFAULT 0",
        ):
            try:
                db.execute(text(ddl))
                db.commit()
            except OperationalError:
                db.rollback()
    finally:
        db.close()


def _ensure_user_is_active_column() -> None:
    db = SessionLocal()
    try:
        db.execute(text("ALTER TABLE users ADD COLUMN is_active BOOLEAN DEFAULT 1"))
        db.commit()
    except OperationalError:
        db.rollback()
    finally:
        db.close()


def _migrate_product_category_text_to_translations() -> None:
    """One-time schema migration (2026-12-01): title/description/subcategory
    moved off Product/Category and into ProductTranslation/
    CategoryTranslation for every language, "ru" included — see
    app/models.py's docstrings for why. Backfills "ru" translation rows
    from the old columns, then drops the old columns via the classic
    SQLite table-rebuild (CREATE new table -> copy rows -> DROP old ->
    RENAME), never `ALTER TABLE ... DROP COLUMN`.

    Two things went wrong before landing on this shape, both found by
    actually running this against the production server, not just
    locally:

    1. `ALTER TABLE ... DROP COLUMN` (SQLite 3.35+) worked fine on this
       dev machine's SQLite 3.46.1 but crash-looped the production
       service — its Python was rebuilt from source there against a much
       older bundled SQLite with no DROP COLUMN support at all
       ("near DROP: syntax error"). The rebuild-via-temp-table approach
       below only ever uses CREATE/INSERT/DROP TABLE/RENAME, which have
       existed in SQLite forever — no version floor.
    2. Leaving the old columns in place *without* dropping them (the fix
       that followed the above) seemed harmless — `Product`/`Category`
       don't map them anymore, so normal ORM reads/writes never touch
       them — but `products.title`/`categories.title` were originally
       declared NOT NULL with no default. Every INSERT for a genuinely
       *new* product (`app/sync/run.py`'s `db.add(Product(**data))` path,
       which naturally omits `title` since the ORM class has no such
       attribute anymore) violated that constraint and crashed the sync
       the moment it hit a product this install hadn't seen before. Not
       hit immediately because most products already existed and only
       went through the `db.merge()` (update) path, which never touches
       unmapped columns either way.

    Idempotent — guarded by `PRAGMA table_info`, so both the backfill and
    the rebuild are no-ops once a table no longer has the old columns.
    Safe to call on every startup."""
    db = SessionLocal()
    try:
        columns = {row[1] for row in db.execute(text("PRAGMA table_info(products)")).fetchall()}
        if "title" in columns:
            db.execute(
                text(
                    """
                    INSERT INTO product_translations (product_id, lang_code, title, description, subcategory)
                    SELECT id, 'ru', title, description, subcategory FROM products
                    WHERE id NOT IN (
                        SELECT product_id FROM product_translations WHERE lang_code = 'ru'
                    )
                    """
                )
            )
            db.commit()
            db.execute(text("DROP TABLE IF EXISTS products_new"))
            db.execute(
                text(
                    """
                    CREATE TABLE products_new (
                        id VARCHAR NOT NULL,
                        category_id VARCHAR NOT NULL,
                        brand VARCHAR,
                        price_lei INTEGER,
                        availability VARCHAR NOT NULL,
                        stock_quantity INTEGER,
                        image_url VARCHAR,
                        is_active BOOLEAN NOT NULL,
                        scraped_at DATETIME NOT NULL,
                        PRIMARY KEY (id),
                        FOREIGN KEY(category_id) REFERENCES categories (id)
                    )
                    """
                )
            )
            db.execute(
                text(
                    """
                    INSERT INTO products_new
                        (id, category_id, brand, price_lei, availability, stock_quantity, image_url, is_active, scraped_at)
                    SELECT id, category_id, brand, price_lei, availability, stock_quantity, image_url, is_active, scraped_at
                    FROM products
                    """
                )
            )
            db.execute(text("DROP TABLE products"))
            db.execute(text("ALTER TABLE products_new RENAME TO products"))
            db.commit()

        category_columns = {
            row[1] for row in db.execute(text("PRAGMA table_info(categories)")).fetchall()
        }
        if "title" in category_columns:
            db.execute(
                text(
                    """
                    INSERT INTO category_translations (category_id, lang_code, title)
                    SELECT id, 'ru', title FROM categories
                    WHERE id NOT IN (
                        SELECT category_id FROM category_translations WHERE lang_code = 'ru'
                    )
                    """
                )
            )
            db.commit()
            db.execute(text("DROP TABLE IF EXISTS categories_new"))
            db.execute(
                text(
                    """
                    CREATE TABLE categories_new (
                        id VARCHAR NOT NULL,
                        icon VARCHAR NOT NULL,
                        PRIMARY KEY (id)
                    )
                    """
                )
            )
            db.execute(text("INSERT INTO categories_new (id, icon) SELECT id, icon FROM categories"))
            db.execute(text("DROP TABLE categories"))
            db.execute(text("ALTER TABLE categories_new RENAME TO categories"))
            db.commit()
    finally:
        db.close()


def _ensure_user_fcm_token_column() -> None:
    db = SessionLocal()
    try:
        db.execute(text("ALTER TABLE users ADD COLUMN fcm_token VARCHAR"))
        db.commit()
    except OperationalError:
        db.rollback()
    finally:
        db.close()


def _ensure_user_unique_indexes() -> None:
    # CREATE INDEX IF NOT EXISTS is supported directly (unlike ADD COLUMN),
    # so no try/except needed — this just no-ops on a second run. Phone
    # wasn't unique before 2026-11-18; the data was checked clean first.
    db = SessionLocal()
    try:
        db.execute(text("CREATE UNIQUE INDEX IF NOT EXISTS ix_users_phone ON users (phone)"))
        db.commit()
    finally:
        db.close()


def _ensure_timestamp_columns() -> None:
    # users/orders already had created_at; order_items/cart_items had neither.
    # SQLite rejects a non-constant ALTER TABLE ... ADD COLUMN DEFAULT (like
    # CURRENT_TIMESTAMP) on a table that already has rows — only an empty
    # table accepts it (cart_items happened to have none yet, which is why
    # a first attempt at this worked for cart_items but silently no-opped,
    # via the caught OperationalError below, for every other table). Fix:
    # add the column with no default, then backfill with UPDATE, which has
    # no such restriction. Going forward, the ORM's own default/onupdate in
    # models.py is what actually sets these values on new/changed rows.
    db = SessionLocal()
    try:
        for ddl in (
            "ALTER TABLE users ADD COLUMN updated_at DATETIME",
            "ALTER TABLE orders ADD COLUMN updated_at DATETIME",
            "ALTER TABLE order_items ADD COLUMN created_at DATETIME",
            "ALTER TABLE order_items ADD COLUMN updated_at DATETIME",
            "ALTER TABLE cart_items ADD COLUMN created_at DATETIME",
            "ALTER TABLE cart_items ADD COLUMN updated_at DATETIME",
        ):
            try:
                db.execute(text(ddl))
                db.commit()
            except OperationalError:
                db.rollback()

        for ddl in (
            "UPDATE users SET updated_at = created_at WHERE updated_at IS NULL",
            "UPDATE orders SET updated_at = created_at WHERE updated_at IS NULL",
            # Order items don't have their own pre-existing timestamp to copy
            # from — backfill from the parent order's created_at instead.
            """UPDATE order_items SET created_at = (
                   SELECT orders.created_at FROM orders WHERE orders.id = order_items.order_id
               ) WHERE created_at IS NULL""",
            "UPDATE order_items SET updated_at = created_at WHERE updated_at IS NULL",
            "UPDATE cart_items SET created_at = CURRENT_TIMESTAMP WHERE created_at IS NULL",
            "UPDATE cart_items SET updated_at = created_at WHERE updated_at IS NULL",
        ):
            try:
                db.execute(text(ddl))
                db.commit()
            except OperationalError:
                db.rollback()
    finally:
        db.close()


def _backfill_order_status_logs() -> None:
    # OrderStatusLog is a brand-new table (2026-11-19) — orders placed before
    # today have no log rows at all. Give each of them one, using the order's
    # current status/updated_at as the best available approximation of "when
    # that status was set" (real history only exists for changes from today
    # onward). Guarded per-order (not just "table is empty") so this stays a
    # no-op on every later restart once real log rows start accumulating.
    db = SessionLocal()
    try:
        logged_order_ids = {row[0] for row in db.query(OrderStatusLog.order_id).distinct()}
        orders = db.query(Order).all()
        for order in orders:
            if order.id in logged_order_ids:
                continue
            db.add(
                OrderStatusLog(
                    order_id=order.id,
                    status=order.status,
                    created_at=order.updated_at or order.created_at,
                )
            )
        db.commit()
    finally:
        db.close()


_ensure_order_address_columns()
_ensure_user_is_active_column()
_ensure_user_fcm_token_column()
_ensure_user_unique_indexes()
_ensure_timestamp_columns()
_backfill_order_status_logs()
_migrate_product_category_text_to_translations()


@app.get("/api/health")
def health():
    return {"status": "ok"}


@app.post("/api/auth/register", response_model=TokenResponse)
def register(payload: RegisterRequest, db: Session = Depends(get_db)):
    if db.query(User).filter(User.email == payload.email).first() is not None:
        raise HTTPException(status_code=409, detail="Email already registered")
    if db.query(User).filter(User.phone == payload.phone).first() is not None:
        raise HTTPException(status_code=409, detail="Phone already registered")

    user = User(
        id=uuid.uuid4().hex,
        name=payload.name,
        email=payload.email,
        phone=payload.phone,
        password_hash=hash_password(payload.password),
    )
    db.add(user)
    db.commit()

    send_welcome_email(user)

    return TokenResponse(access_token=create_access_token(user.id))


@app.post("/api/auth/login", response_model=TokenResponse)
def login(payload: LoginRequest, db: Session = Depends(get_db)):
    user = db.query(User).filter(User.email == payload.email).first()
    if (
        user is None
        or not user.is_active
        or not verify_password(payload.password, user.password_hash)
    ):
        # Same generic error for a wrong password and a deactivated account —
        # don't let the response disclose that the account exists at all.
        raise HTTPException(status_code=401, detail="Invalid email or password")

    return TokenResponse(access_token=create_access_token(user.id))


@app.get("/api/auth/me", response_model=UserOut)
def get_me(current_user: User = Depends(get_current_user)):
    return current_user


@app.put("/api/auth/me", response_model=UserOut)
def update_me(
    payload: ProfileUpdateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    current_user.name = payload.name
    current_user.phone = payload.phone
    db.commit()
    db.refresh(current_user)
    return current_user


@app.put("/api/auth/me/fcm-token", status_code=204)
def update_fcm_token(
    payload: FcmTokenRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    # Overwrites any previous token — one device per user for now (see
    # User.fcm_token's docstring in models.py).
    current_user.fcm_token = payload.fcm_token
    db.commit()


@app.delete("/api/auth/me", status_code=204)
def deactivate_me(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    # Soft-delete only — WishlistItem/Order reference this user by id and
    # must keep resolving. get_current_user already rejects is_active=False,
    # so this token (and any future login) stops working immediately.
    current_user.is_active = False
    db.commit()


@app.get("/api/wishlist", response_model=list[ProductOut])
def get_wishlist(
    lang: str = Depends(get_lang),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    products = (
        db.query(Product)
        .join(WishlistItem, WishlistItem.product_id == Product.id)
        .filter(WishlistItem.user_id == current_user.id)
        .all()
    )
    return localize_products(products, lang, db)


@app.post("/api/wishlist/{product_id}", status_code=204)
def add_to_wishlist(
    product_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if db.get(Product, product_id) is None:
        raise HTTPException(status_code=404, detail="Product not found")

    if db.get(WishlistItem, (current_user.id, product_id)) is None:
        db.add(WishlistItem(user_id=current_user.id, product_id=product_id))
        db.commit()


@app.delete("/api/wishlist/{product_id}", status_code=204)
def remove_from_wishlist(
    product_id: str,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    existing = db.get(WishlistItem, (current_user.id, product_id))
    if existing is not None:
        db.delete(existing)
        db.commit()


@app.get("/api/cart", response_model=list[CartItemOut])
def get_cart(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return db.query(CartItem).filter(CartItem.user_id == current_user.id).all()


@app.put("/api/cart/{product_id}", response_model=list[CartItemOut])
def set_cart_item_quantity(
    product_id: str,
    payload: CartSetQuantityRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if db.get(Product, product_id) is None:
        raise HTTPException(status_code=404, detail="Product not found")

    existing = db.get(CartItem, (current_user.id, product_id))
    if payload.quantity <= 0:
        if existing is not None:
            db.delete(existing)
            db.commit()
    elif existing is None:
        db.add(CartItem(user_id=current_user.id, product_id=product_id, quantity=payload.quantity))
        db.commit()
    else:
        existing.quantity = payload.quantity
        db.commit()

    return db.query(CartItem).filter(CartItem.user_id == current_user.id).all()


@app.delete("/api/cart", status_code=204)
def clear_cart(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    db.query(CartItem).filter(CartItem.user_id == current_user.id).delete()
    db.commit()


@app.post("/api/orders", response_model=OrderOut)
def create_order(
    payload: OrderCreateRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    if not payload.items:
        raise HTTPException(status_code=400, detail="Order must have at least one item")

    order = Order(
        user_id=current_user.id,
        status="PENDING",
        delivery_method=payload.delivery_method,
        delivery_label=payload.delivery_label,
        payment_method=payload.payment_method,
        payment_label=payload.payment_label,
        contact_name=payload.contact_name,
        contact_phone=payload.contact_phone,
        delivery_address=payload.delivery_address,
        clarify_address_with_operator=payload.clarify_address_with_operator,
        total_lei=0,
    )

    total_lei = 0
    for item in payload.items:
        product = db.get(Product, item.product_id)
        if product is None:
            raise HTTPException(status_code=404, detail=f"Product not found: {item.product_id}")

        # Snapshot title/price from the catalog now — never trust a client-sent price.
        # Always "ru": the admin panel/order emails are RU-only regardless of
        # which language the customer was browsing in.
        price_lei = product.price_lei or 0
        total_lei += price_lei * item.quantity
        order.items.append(
            OrderItem(
                product_id=product.id,
                title=get_product_title(product.id, "ru", db),
                price_lei=price_lei,
                quantity=item.quantity,
            )
        )

    order.total_lei = total_lei
    db.add(order)
    db.commit()
    db.refresh(order)

    db.add(OrderStatusLog(order_id=order.id, status=order.status))
    db.commit()

    send_order_notification(order)
    send_order_received_email(order, current_user.email)

    return order


@app.get("/api/orders", response_model=list[OrderOut])
def list_orders(current_user: User = Depends(get_current_user), db: Session = Depends(get_db)):
    return (
        db.query(Order)
        .filter(Order.user_id == current_user.id)
        .order_by(Order.created_at.desc())
        .all()
    )


@app.get("/api/orders/{order_id}", response_model=OrderOut)
def get_order(
    order_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    order = db.get(Order, order_id)
    if order is None or order.user_id != current_user.id:
        raise HTTPException(status_code=404, detail="Order not found")
    return order


@app.get("/api/categories", response_model=list[CategoryOut])
def list_categories(lang: str = Depends(get_lang), db: Session = Depends(get_db)):
    return localize_categories(db.query(Category).all(), lang, db)


@app.get("/api/categories/{category_id}/products", response_model=list[ProductOut])
def list_category_products(
    category_id: str,
    brand: str | None = None,
    subcategory: str | None = None,
    lang: str = Depends(get_lang),
    db: Session = Depends(get_db),
):
    if db.get(Category, category_id) is None:
        raise HTTPException(status_code=404, detail="Category not found")

    query = db.query(Product).filter(
        Product.category_id == category_id, Product.is_active == True  # noqa: E712
    )
    if brand:
        query = query.filter(Product.brand == brand)
    if subcategory:
        # The chip label the client sends back is whatever language it was
        # shown in — subcategory only exists in the translation table now,
        # same lookup shape for "ru" and "ro".
        matching_ids = db.query(ProductTranslation.product_id).filter(
            ProductTranslation.lang_code == lang,
            ProductTranslation.subcategory == subcategory,
        )
        query = query.filter(Product.id.in_(matching_ids))
    return localize_products(query.all(), lang, db)


@app.get("/api/products/{product_id}", response_model=ProductOut)
def get_product(product_id: str, lang: str = Depends(get_lang), db: Session = Depends(get_db)):
    product = db.get(Product, product_id)
    if product is None:
        raise HTTPException(status_code=404, detail="Product not found")
    return localize_products([product], lang, db)[0]


@app.get("/api/products/{product_id}/related", response_model=list[ProductOut])
def get_related_products(
    product_id: str, lang: str = Depends(get_lang), db: Session = Depends(get_db)
):
    product = db.get(Product, product_id)
    if product is None:
        raise HTTPException(status_code=404, detail="Product not found")

    related = (
        db.query(Product)
        .filter(
            Product.category_id == product.category_id,
            Product.id != product_id,
            Product.is_active == True,  # noqa: E712
        )
        .limit(6)
        .all()
    )
    return localize_products(related, lang, db)


@app.get("/api/search", response_model=list[ProductOut])
def search_products(q: str, lang: str = Depends(get_lang), db: Session = Depends(get_db)):
    needle = f"%{q.strip()}%"
    # For "ro", also match the "ru" title — a Romanian-typed query often
    # won't appear in the Romanian title's exact wording either, and
    # widening to both keeps today's search recall unchanged now that "ru"
    # moved into the same translation table "ro" already lived in.
    langs_to_match = ["ro", "ru"] if lang == "ro" else ["ru"]
    matching_ids = db.query(ProductTranslation.product_id).filter(
        ProductTranslation.lang_code.in_(langs_to_match),
        ProductTranslation.title.ilike(needle),
    )
    query = db.query(Product).filter(
        Product.is_active == True,  # noqa: E712
        Product.id.in_(matching_ids),
    )
    products = query.limit(50).all()
    return localize_products(products, lang, db)
