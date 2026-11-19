"""Order notification email — the store's only way to learn about a new
order today (no admin UI on our own Order table yet, see CLAUDE.md Phase 3c
notes). Failure to send never blocks order creation: an order that saved to
the DB but failed to email is recoverable (the store can still be told by
phone), while losing the order itself over an SMTP hiccup is not.
"""

import logging
import smtplib
from email.message import EmailMessage
from html import escape

from app.config import (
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


def _send_email(subject: str, to: str, plain_text: str, html: str, log_ref: str) -> None:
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


def _build_html(order: Order) -> str:
    def _row(item):
        subtotal = item.price_lei * item.quantity
        unit_price_hint = (
            f'<br/><span style="font-size:12px;color:#999;">{item.price_lei} Lei/шт</span>'
            if item.quantity > 1
            else ""
        )
        return f"""
        <tr>
          <td style="padding:10px 0;border-bottom:1px solid #eee;color:#111;">{escape(item.title)}{unit_price_hint}</td>
          <td style="padding:10px 24px;border-bottom:1px solid #eee;color:#666;text-align:center;">×{item.quantity}</td>
          <td style="padding:10px 0;border-bottom:1px solid #eee;color:#111;text-align:right;white-space:nowrap;">{subtotal} Lei</td>
        </tr>"""

    rows = "".join(_row(item) for item in order.items)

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

    return f"""\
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


def _build_order_received_html(order: Order) -> str:
    def _row(item):
        subtotal = item.price_lei * item.quantity
        unit_price_hint = (
            f'<br/><span style="font-size:12px;color:#999;">{item.price_lei} Lei/шт</span>'
            if item.quantity > 1
            else ""
        )
        return f"""
        <tr>
          <td style="padding:10px 0;border-bottom:1px solid #eee;color:#111;">{escape(item.title)}{unit_price_hint}</td>
          <td style="padding:10px 24px;border-bottom:1px solid #eee;color:#666;text-align:center;">×{item.quantity}</td>
          <td style="padding:10px 0;border-bottom:1px solid #eee;color:#111;text-align:right;white-space:nowrap;">{subtotal} Lei</td>
        </tr>"""

    rows = "".join(_row(item) for item in order.items)

    return f"""\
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


def send_order_received_email(order: Order, recipient_email: str) -> None:
    _send_email(
        subject=f"Slaider: заказ №{order.id} принят в обработку",
        to=recipient_email,
        plain_text=_build_order_received_plain_text(order),
        html=_build_order_received_html(order),
        log_ref=f"order #{order.id} received confirmation",
    )


def send_order_notification(order: Order) -> None:
    if not STORE_NOTIFICATION_EMAIL:
        logger.warning(
            "STORE_NOTIFICATION_EMAIL not set in .env — skipping notification email for order #%s",
            order.id,
        )
        return

    _send_email(
        subject=f"Slaider: новый заказ №{order.id}",
        to=STORE_NOTIFICATION_EMAIL,
        plain_text=_build_plain_text(order),
        html=_build_html(order),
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


def _build_status_update_html(order: Order, status_label: str) -> str:
    def _row(item):
        subtotal = item.price_lei * item.quantity
        unit_price_hint = (
            f'<br/><span style="font-size:12px;color:#999;">{item.price_lei} Lei/шт</span>'
            if item.quantity > 1
            else ""
        )
        return f"""
        <tr>
          <td style="padding:10px 0;border-bottom:1px solid #eee;color:#111;">{escape(item.title)}{unit_price_hint}</td>
          <td style="padding:10px 24px;border-bottom:1px solid #eee;color:#666;text-align:center;">×{item.quantity}</td>
          <td style="padding:10px 0;border-bottom:1px solid #eee;color:#111;text-align:right;white-space:nowrap;">{subtotal} Lei</td>
        </tr>"""

    rows = "".join(_row(item) for item in order.items)

    return f"""\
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


def send_order_status_update_email(order: Order, recipient_email: str) -> None:
    status_label = _STATUS_LABELS.get(order.status, order.status)
    _send_email(
        subject=f"Slaider: статус заказа №{order.id} — {status_label}",
        to=recipient_email,
        plain_text=_build_status_update_plain_text(order, status_label),
        html=_build_status_update_html(order, status_label),
        log_ref=f"order #{order.id} status update ({order.status})",
    )
