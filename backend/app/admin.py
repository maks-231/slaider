"""Minimal order admin panel — the only way today to see new orders in one
place and move them out of PENDING (see CLAUDE.md Phase 3c notes: status was
stuck at PENDING forever because no admin surface existed to change it).

Single shared password (ADMIN_PASSWORD in .env), no per-admin accounts — this
is a tool for whoever at the store is handling orders, not a multi-user
system. The session cookie reuses the existing JWT helpers from security.py
with a fixed "admin" subject instead of a real User id.
"""

from datetime import datetime, timedelta, timezone
from html import escape

import jwt
from fastapi import APIRouter, Depends, Form, Request
from fastapi.responses import HTMLResponse, RedirectResponse
from sqlalchemy.orm import Session

from app.config import ADMIN_PASSWORD, JWT_ALGORITHM, JWT_SECRET_KEY
from app.db import get_db
from app.models import Order

router = APIRouter(prefix="/admin")

_COOKIE_NAME = "admin_session"
_SESSION_MINUTES = 60 * 12  # 12 hours — re-login once a day is fine for this tool
_STATUSES = ["PENDING", "DELIVERED", "CANCELLED"]

_PAGE_STYLE = """
  body{font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;background:#f4f5f7;margin:0;padding:24px;color:#111;}
  table{width:100%;border-collapse:collapse;background:#fff;border-radius:8px;overflow:hidden;}
  th,td{padding:10px 12px;border-bottom:1px solid #eee;text-align:left;font-size:14px;vertical-align:top;}
  th{background:#2563EB;color:#fff;font-weight:600;}
  select{padding:4px 6px;}
  button{padding:5px 12px;border:none;border-radius:6px;background:#2563EB;color:#fff;cursor:pointer;}
  input[type=password]{padding:8px;width:240px;}
  .top{display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;}
  a{color:#2563EB;}
  #toast{position:fixed;top:20px;right:20px;background:#16a34a;color:#fff;padding:12px 18px;
    border-radius:8px;font-size:14px;box-shadow:0 4px 12px rgba(0,0,0,.15);
    opacity:0;transform:translateY(-8px);transition:opacity .2s,transform .2s;}
  #toast.show{opacity:1;transform:translateY(0);}
"""

_TOAST_SCRIPT = """
<script>
  const t = document.getElementById('toast');
  if (t) {
    requestAnimationFrame(() => t.classList.add('show'));
    setTimeout(() => t.classList.remove('show'), 2500);
  }
</script>
"""


def _toast_html(message: str) -> str:
    return f'<div id="toast">{escape(message)}</div>{_TOAST_SCRIPT}'


def _make_admin_session_token() -> str:
    expires_at = datetime.now(timezone.utc) + timedelta(minutes=_SESSION_MINUTES)
    return jwt.encode({"sub": "admin", "exp": expires_at}, JWT_SECRET_KEY, algorithm=JWT_ALGORITHM)


def _is_valid_admin_session(request: Request) -> bool:
    token = request.cookies.get(_COOKIE_NAME)
    if not token:
        return False
    try:
        payload = jwt.decode(token, JWT_SECRET_KEY, algorithms=[JWT_ALGORITHM])
    except jwt.InvalidTokenError:
        return False
    return payload.get("sub") == "admin"


def _require_admin(request: Request):
    if not _is_valid_admin_session(request):
        return RedirectResponse(url="/admin/login", status_code=303)
    return None


@router.get("/login", response_class=HTMLResponse)
def login_page(error: bool = False):
    error_html = '<p style="color:#c0392b;">Неверный пароль.</p>' if error else ""
    return f"""\
<!doctype html><html><head><meta charset="utf-8"><title>Slaider admin</title>
<style>{_PAGE_STYLE}</style></head><body>
  <h2>Вход в админку заказов</h2>
  {error_html}
  <form method="post" action="/admin/login">
    <input type="password" name="password" placeholder="Пароль" autofocus>
    <button type="submit">Войти</button>
  </form>
</body></html>"""


@router.post("/login")
def login_submit(password: str = Form(...)):
    if not ADMIN_PASSWORD or password != ADMIN_PASSWORD:
        return RedirectResponse(url="/admin/login?error=1", status_code=303)

    response = RedirectResponse(url="/admin/orders", status_code=303)
    response.set_cookie(
        _COOKIE_NAME,
        _make_admin_session_token(),
        max_age=_SESSION_MINUTES * 60,
        httponly=True,
        samesite="lax",
    )
    return response


@router.get("/logout")
def logout():
    response = RedirectResponse(url="/admin/login", status_code=303)
    response.delete_cookie(_COOKIE_NAME)
    return response


@router.get("/orders", response_class=HTMLResponse)
def orders_page(request: Request, saved: int | None = None, db: Session = Depends(get_db)):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    orders = db.query(Order).order_by(Order.created_at.desc()).all()

    rows = []
    for order in orders:
        items_html = "<br>".join(
            f"{escape(item.title)} ×{item.quantity}" for item in order.items
        )
        options_html = "".join(
            f'<option value="{s}"{" selected" if s == order.status else ""}>{s}</option>'
            for s in _STATUSES
        )
        rows.append(f"""
        <tr>
          <td>№{order.id}</td>
          <td>{order.created_at.strftime("%Y-%m-%d %H:%M")}</td>
          <td>{escape(order.contact_name)}<br><a href="tel:{escape(order.contact_phone)}">{escape(order.contact_phone)}</a></td>
          <td>{items_html}</td>
          <td>{escape(order.delivery_label)}</td>
          <td>{escape(order.payment_label)}</td>
          <td>{order.total_lei} Lei</td>
          <td>
            <form method="post" action="/admin/orders/{order.id}/status" style="display:flex;gap:6px;">
              <select name="status">{options_html}</select>
              <button type="submit">Сохранить</button>
            </form>
          </td>
        </tr>""")

    toast = _toast_html(f"Заказ №{saved} обновлён") if saved is not None else ""

    return f"""\
<!doctype html><html><head><meta charset="utf-8"><title>Slaider admin — заказы</title>
<style>{_PAGE_STYLE}</style></head><body>
  {toast}
  <div class="top">
    <h2>Заказы ({len(orders)})</h2>
    <a href="/admin/logout">Выйти</a>
  </div>
  <table>
    <tr>
      <th>№</th><th>Дата</th><th>Клиент</th><th>Товары</th>
      <th>Доставка</th><th>Оплата</th><th>Сумма</th><th>Статус</th>
    </tr>
    {"".join(rows)}
  </table>
</body></html>"""


@router.post("/orders/{order_id}/status")
def update_status(order_id: int, request: Request, status: str = Form(...), db: Session = Depends(get_db)):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    if status not in _STATUSES:
        return RedirectResponse(url="/admin/orders", status_code=303)

    order = db.get(Order, order_id)
    if order is not None:
        order.status = status
        db.commit()

    return RedirectResponse(url=f"/admin/orders?saved={order_id}", status_code=303)
