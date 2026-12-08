"""Order notification email — the store's only way to learn about a new
order today (no admin UI on our own Order table yet, see CLAUDE.md Phase 3c
notes). Failure to send never blocks order creation: an order that saved to
the DB but failed to email is recoverable (the store can still be told by
phone), while losing the order itself over an SMTP hiccup is not.
"""

import logging
import mimetypes
import smtplib
from email.message import EmailMessage
from html import escape
from pathlib import Path
from urllib.parse import urlparse

from app.config import (
    CSCART_IMAGES_DIR,
    SMTP_FROM,
    SMTP_HOST,
    SMTP_PASSWORD,
    SMTP_PORT,
    SMTP_USERNAME,
    STORE_NOTIFICATION_EMAIL,
)
from app.models import Order, User

logger = logging.getLogger(__name__)

# Inline styles only — most email clients (incl. Gmail) strip <style> blocks.
_ACCENT = "#2563EB"  # matches ui/theme's blue accent (Color.kt)


# (cid, image_bytes, subtype) tuples to embed inline in a message — collected
# while rows are built, then attached to the HTML part by _send_email.
InlineImage = tuple[str, bytes, str]


def _fetch_image_bytes(url: str) -> tuple[bytes, str] | None:
    """Reads an image to embed inline (as a cid: attachment) rather than
    link to directly. Linking directly doesn't work here: Gmail/Outlook etc.
    load <img> sources through their own server-side image proxy, which can't
    reach a LAN-only address — not from the recipient's own network, so a
    plain <img src="http://192.168...)"> would silently never render.
    Reads the file straight off disk (CSCART_IMAGES_DIR) instead of over HTTP
    — this backend and the CS-Cart image store are on the same machine, so
    there's no need to round-trip through CSCART_PUBLIC_BASE_URL (or the
    docker container behind it) just to read bytes it already has local
    access to. Never raises — a missing/unreadable image just means that row
    falls back to the placeholder box, not a failed email send."""
    try:
        filename = Path(urlparse(url).path).name
        path = Path(CSCART_IMAGES_DIR) / "0" / filename
        content = path.read_bytes()
        content_type = mimetypes.guess_type(filename)[0] or "image/jpeg"
        subtype = content_type.split("/", 1)[-1]
        return content, subtype
    except Exception:
        logger.warning("Failed to read product image for email (%s)", url, exc_info=True)
        return None


def _item_row_html(item, images: list[InlineImage]) -> str:
    """One <tr> for an order item, shared by every HTML email that lists
    order items. Image is read live from OrderItem.product.image_url (not
    snapshotted like title/price_lei) — fine since products are only ever
    soft-deleted, so this always resolves even for a past/discontinued item.
    Appends to `images` (mutated in place) when a fetch succeeds, so the
    caller can attach the bytes to the message after building all rows."""
    subtotal = item.price_lei * item.quantity
    unit_price_hint = (
        f'<br/><span style="font-size:12px;color:#999;">{item.price_lei} Lei/шт</span>'
        if item.quantity > 1
        else ""
    )
    image_url = item.product.image_url if item.product else None
    image_cell = '<div style="width:48px;height:48px;border-radius:6px;background:#f4f5f7;"></div>'
    if image_url:
        fetched = _fetch_image_bytes(image_url)
        if fetched is not None:
            content, subtype = fetched
            cid = f"product-image-{len(images)}"
            images.append((cid, content, subtype))
            image_cell = (
                f'<img src="cid:{cid}" width="48" height="48" alt="" '
                'style="width:48px;height:48px;border-radius:6px;object-fit:cover;'
                'background:#f4f5f7;display:block;">'
            )
    return f"""
    <tr>
      <td style="padding:10px 0;border-bottom:1px solid #eee;width:48px;">{image_cell}</td>
      <td style="padding:10px 0 10px 12px;border-bottom:1px solid #eee;color:#111;">{escape(item.title)}{unit_price_hint}</td>
      <td style="padding:10px 24px;border-bottom:1px solid #eee;color:#666;text-align:center;">×{item.quantity}</td>
      <td style="padding:10px 0;border-bottom:1px solid #eee;color:#111;text-align:right;white-space:nowrap;">{subtotal} Lei</td>
    </tr>"""


def _send_email(
    subject: str,
    to: str,
    plain_text: str,
    html: str,
    log_ref: str,
    images: list[InlineImage] | None = None,
) -> None:
    if not SMTP_HOST or not SMTP_PORT or not SMTP_USERNAME or not SMTP_PASSWORD:
        logger.warning(
            "SMTP_HOST/SMTP_PORT/SMTP_USERNAME/SMTP_PASSWORD not fully set in "
            ".env — skipping email (%s)",
            log_ref,
        )
        return

    message = EmailMessage()
    message["Subject"] = subject
    message["From"] = SMTP_FROM
    message["To"] = to
    message.set_content(plain_text)
    message.add_alternative(html, subtype="html")

    if images:
        # The html part just became get_payload()[1] (index 0 is the plain-
        # text alternative) — add_related wraps it in multipart/related and
        # attaches each image as an inline sibling referenced by its cid.
        html_part = message.get_payload()[1]
        for cid, content, subtype in images:
            html_part.add_related(content, maintype="image", subtype=subtype, cid=f"<{cid}>")

    try:
        with smtplib.SMTP(SMTP_HOST, SMTP_PORT, timeout=10) as smtp:
            smtp.starttls()
            smtp.login(SMTP_USERNAME, SMTP_PASSWORD)
            smtp.send_message(message)
    except Exception:
        logger.exception("Failed to send email (%s)", log_ref)


def _build_plain_text(order: Order) -> str:
    lines = [
        f"Новый заказ №{order.id}",
        "",
        f"Клиент: {order.contact_name} ({order.contact_phone})",
        f"Доставка: {order.delivery_label}",
    ]
    if order.delivery_address:
        lines.append(f"Адрес: {order.delivery_address}")
    if order.clarify_address_with_operator:
        lines.append("Адрес нужно уточнить у клиента по телефону")
    lines += [
        f"Оплата: {order.payment_label}",
        "",
        "Товары:",
    ]
    for item in order.items:
        subtotal = item.price_lei * item.quantity
        lines.append(f"  - {item.title} x{item.quantity} ({item.price_lei} Lei/шт) — {subtotal} Lei")
    lines.append("")
    lines.append(f"Итого: {order.total_lei} Lei")
    return "\n".join(lines)


def _build_html(order: Order) -> tuple[str, list[InlineImage]]:
    images: list[InlineImage] = []
    rows = "".join(_item_row_html(item, images) for item in order.items)

    address_row = ""
    if order.delivery_address:
        address_row = f"""
            <tr>
              <td style="color:#888;padding:4px 0;">Адрес</td>
              <td style="color:#111;">{escape(order.delivery_address)}</td>
            </tr>"""
    if order.clarify_address_with_operator:
        address_row += f"""
            <tr>
              <td style="color:#888;padding:4px 0;"></td>
              <td style="color:{_ACCENT};font-weight:600;">Уточнить адрес у клиента по телефону</td>
            </tr>"""

    html = f"""\
<!doctype html>
<html>
  <body style="margin:0;padding:24px;background:#f4f5f7;font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;">
    <table role="presentation" width="100%" style="max-width:560px;margin:0 auto;background:#fff;border-radius:12px;overflow:hidden;border:1px solid #eee;">
      <tr>
        <td style="background:{_ACCENT};padding:20px 24px;">
          <span style="color:#fff;font-size:18px;font-weight:700;">Slaider — новый заказ №{order.id}</span>
        </td>
      </tr>
      <tr>
        <td style="padding:24px;">
          <table role="presentation" width="100%" style="margin-bottom:20px;font-size:14px;">
            <tr>
              <td style="color:#888;padding:4px 0;width:140px;">Клиент</td>
              <td style="color:#111;font-weight:600;">{escape(order.contact_name)}</td>
            </tr>
            <tr>
              <td style="color:#888;padding:4px 0;">Телефон</td>
              <td style="color:#111;"><a href="tel:{escape(order.contact_phone)}" style="color:{_ACCENT};text-decoration:none;">{escape(order.contact_phone)}</a></td>
            </tr>
            <tr>
              <td style="color:#888;padding:4px 0;">Доставка</td>
              <td style="color:#111;">{escape(order.delivery_label)}</td>
            </tr>{address_row}
            <tr>
              <td style="color:#888;padding:4px 0;">Оплата</td>
              <td style="color:#111;">{escape(order.payment_label)}</td>
            </tr>
          </table>

          <table role="presentation" width="100%" style="font-size:14px;border-collapse:collapse;">
            {rows}
          </table>

          <table role="presentation" width="100%" style="margin-top:16px;">
            <tr>
              <td style="font-size:15px;color:#111;font-weight:700;">Итого</td>
              <td style="font-size:18px;color:{_ACCENT};font-weight:700;text-align:right;">{order.total_lei} Lei</td>
            </tr>
          </table>
        </td>
      </tr>
    </table>
  </body>
</html>"""
    return html, images


def _build_order_received_plain_text(order: Order) -> str:
    lines = [
        f"Здравствуйте, {order.contact_name}!",
        "",
        f"Ваш заказ №{order.id} принят в обработку.",
        "Наш менеджер свяжется с вами в ближайшее время, чтобы подтвердить "
        "детали заказа и оплату.",
        "",
        "Товары:",
    ]
    for item in order.items:
        subtotal = item.price_lei * item.quantity
        lines.append(f"  - {item.title} x{item.quantity} ({item.price_lei} Lei/шт) — {subtotal} Lei")
    lines.append("")
    lines.append(f"Итого: {order.total_lei} Lei")
    return "\n".join(lines)


def _build_order_received_html(order: Order) -> tuple[str, list[InlineImage]]:
    images: list[InlineImage] = []
    rows = "".join(_item_row_html(item, images) for item in order.items)

    html = f"""\
<!doctype html>
<html>
  <body style="margin:0;padding:24px;background:#f4f5f7;font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;">
    <table role="presentation" width="100%" style="max-width:560px;margin:0 auto;background:#fff;border-radius:12px;overflow:hidden;border:1px solid #eee;">
      <tr>
        <td style="background:{_ACCENT};padding:20px 24px;">
          <span style="color:#fff;font-size:18px;font-weight:700;">Slaider — заказ №{order.id} принят</span>
        </td>
      </tr>
      <tr>
        <td style="padding:24px;color:#111;font-size:14px;line-height:1.6;">
          <p style="margin-top:0;">Здравствуйте, {escape(order.contact_name)}!</p>
          <p>Ваш заказ №{order.id} принят в обработку. Наш менеджер свяжется с вами в ближайшее время, чтобы подтвердить детали заказа и оплату.</p>

          <table role="presentation" width="100%" style="margin-top:16px;font-size:14px;border-collapse:collapse;">
            {rows}
          </table>

          <table role="presentation" width="100%" style="margin-top:16px;">
            <tr>
              <td style="font-size:15px;color:#111;font-weight:700;">Итого</td>
              <td style="font-size:18px;color:{_ACCENT};font-weight:700;text-align:right;">{order.total_lei} Lei</td>
            </tr>
          </table>
        </td>
      </tr>
    </table>
  </body>
</html>"""
    return html, images


def send_test_email(to: str) -> bool:
    """Admin panel's "send test email" button (app/admin.py's /system page) —
    unlike every other send_* here, the caller needs to know whether it
    actually went out, since the whole point is verifying SMTP_* values
    before trusting them for real order emails. Note this checks whatever
    SMTP_*/STORE_NOTIFICATION_EMAIL are currently loaded in this process, not
    a pending .env edit — config.py only re-reads .env on the next restart.
    """
    if not SMTP_HOST or not SMTP_PORT or not SMTP_USERNAME or not SMTP_PASSWORD:
        return False

    message = EmailMessage()
    message["Subject"] = "Slaider admin — тестовое письмо"
    message["From"] = SMTP_FROM
    message["To"] = to
    message.set_content(
        "Это тестовое письмо, отправленное из админ-панели Slaider.\n"
        "Если вы его получили — текущие настройки SMTP работают верно."
    )
    try:
        with smtplib.SMTP(SMTP_HOST, SMTP_PORT, timeout=10) as smtp:
            smtp.starttls()
            smtp.login(SMTP_USERNAME, SMTP_PASSWORD)
            smtp.send_message(message)
        return True
    except Exception:
        logger.exception("Failed to send test email")
        return False


def send_order_received_email(order: Order, recipient_email: str) -> None:
    html, images = _build_order_received_html(order)
    _send_email(
        subject=f"Slaider: заказ №{order.id} принят в обработку",
        to=recipient_email,
        plain_text=_build_order_received_plain_text(order),
        html=html,
        images=images,
        log_ref=f"order #{order.id} received confirmation",
    )


def send_order_notification(order: Order) -> None:
    if not STORE_NOTIFICATION_EMAIL:
        logger.warning(
            "STORE_NOTIFICATION_EMAIL not set in .env — skipping notification email for order #%s",
            order.id,
        )
        return

    html, images = _build_html(order)
    _send_email(
        subject=f"Slaider: новый заказ №{order.id}",
        to=STORE_NOTIFICATION_EMAIL,
        plain_text=_build_plain_text(order),
        html=html,
        images=images,
        log_ref=f"order #{order.id} notification",
    )


def _build_welcome_plain_text(user: User) -> str:
    return (
        f"Здравствуйте, {user.name}!\n\n"
        "Ваш аккаунт в приложении Slaider успешно создан.\n"
        f"Email: {user.email}\n\n"
        "Теперь вы можете входить в приложение, оформлять заказы и сохранять "
        "товары в отложенные."
    )


def _build_welcome_html(user: User) -> str:
    return f"""\
<!doctype html>
<html>
  <body style="margin:0;padding:24px;background:#f4f5f7;font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;">
    <table role="presentation" width="100%" style="max-width:560px;margin:0 auto;background:#fff;border-radius:12px;overflow:hidden;border:1px solid #eee;">
      <tr>
        <td style="background:{_ACCENT};padding:20px 24px;">
          <span style="color:#fff;font-size:18px;font-weight:700;">Slaider</span>
        </td>
      </tr>
      <tr>
        <td style="padding:24px;color:#111;font-size:14px;line-height:1.6;">
          <p style="margin-top:0;">Здравствуйте, {escape(user.name)}!</p>
          <p>Ваш аккаунт в приложении Slaider успешно создан.</p>
          <p style="color:#888;">Email: {escape(user.email)}</p>
          <p>Теперь вы можете входить в приложение, оформлять заказы и сохранять товары в отложенные.</p>
        </td>
      </tr>
    </table>
  </body>
</html>"""


def send_welcome_email(user: User) -> None:
    _send_email(
        subject="Slaider: регистрация прошла успешно",
        to=user.email,
        plain_text=_build_welcome_plain_text(user),
        html=_build_welcome_html(user),
        log_ref=f"welcome email for user {user.id}",
    )


# Same labels as ui/common/OrderStatusBadge.kt on Android — keep in sync.
_STATUS_LABELS = {
    "PENDING": "В обработке",
    "DELIVERED": "Доставлен",
    "CANCELLED": "Отменён",
}


def _build_status_update_plain_text(order: Order, status_label: str) -> str:
    lines = [
        f"Здравствуйте, {order.contact_name}!",
        "",
        f"Статус вашего заказа №{order.id} изменился: {status_label}.",
        "",
        "Товары:",
    ]
    for item in order.items:
        subtotal = item.price_lei * item.quantity
        lines.append(f"  - {item.title} x{item.quantity} ({item.price_lei} Lei/шт) — {subtotal} Lei")
    lines += [
        "",
        f"Итого: {order.total_lei} Lei",
        f"Доставка: {order.delivery_label}",
    ]
    return "\n".join(lines)


def _build_status_update_html(order: Order, status_label: str) -> tuple[str, list[InlineImage]]:
    images: list[InlineImage] = []
    rows = "".join(_item_row_html(item, images) for item in order.items)

    html = f"""\
<!doctype html>
<html>
  <body style="margin:0;padding:24px;background:#f4f5f7;font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;">
    <table role="presentation" width="100%" style="max-width:560px;margin:0 auto;background:#fff;border-radius:12px;overflow:hidden;border:1px solid #eee;">
      <tr>
        <td style="background:{_ACCENT};padding:20px 24px;">
          <span style="color:#fff;font-size:18px;font-weight:700;">Slaider — заказ №{order.id}</span>
        </td>
      </tr>
      <tr>
        <td style="padding:24px;color:#111;font-size:14px;line-height:1.6;">
          <p style="margin-top:0;">Здравствуйте, {escape(order.contact_name)}!</p>
          <p>Статус вашего заказа изменился: <strong>{escape(status_label)}</strong></p>

          <table role="presentation" width="100%" style="margin-top:16px;font-size:14px;border-collapse:collapse;">
            {rows}
          </table>

          <table role="presentation" width="100%" style="margin-top:16px;">
            <tr>
              <td style="font-size:15px;color:#111;font-weight:700;">Итого</td>
              <td style="font-size:18px;color:{_ACCENT};font-weight:700;text-align:right;">{order.total_lei} Lei</td>
            </tr>
            <tr>
              <td style="color:#888;padding:4px 0;">Доставка</td>
              <td style="color:#111;text-align:right;">{escape(order.delivery_label)}</td>
            </tr>
          </table>
        </td>
      </tr>
    </table>
  </body>
</html>"""
    return html, images


def send_order_status_update_email(order: Order, recipient_email: str) -> None:
    status_label = _STATUS_LABELS.get(order.status, order.status)
    html, images = _build_status_update_html(order, status_label)
    _send_email(
        subject=f"Slaider: статус заказа №{order.id} — {status_label}",
        to=recipient_email,
        plain_text=_build_status_update_plain_text(order, status_label),
        html=html,
        images=images,
        log_ref=f"order #{order.id} status update ({order.status})",
    )
