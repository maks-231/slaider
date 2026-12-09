"""Minimal order admin panel — the only way today to see new orders in one
place and move them out of PENDING (see CLAUDE.md Phase 3c notes: status was
stuck at PENDING forever because no admin surface existed to change it).

Single shared password (ADMIN_PASSWORD in .env), no per-admin accounts — this
is a tool for whoever at the store is handling orders, not a multi-user
system. The session cookie reuses the existing JWT helpers from security.py
with a fixed "admin" subject instead of a real User id.
"""

import os
import re
import secrets
import shutil
import subprocess
import threading
import time
from datetime import datetime, timedelta, timezone
from html import escape
from pathlib import Path
from urllib.parse import quote

import jwt
from fastapi import APIRouter, BackgroundTasks, Depends, Form, HTTPException, Request
from fastapi.responses import FileResponse, HTMLResponse, RedirectResponse
from sqlalchemy import String, cast, func, or_
from sqlalchemy.orm import Session

from app.config import (
    ADMIN_PASSWORD,
    JWT_ALGORITHM,
    JWT_SECRET_KEY,
    SMTP_FROM,
    SMTP_HOST,
    SMTP_PORT,
    SMTP_USERNAME,
    STORE_NOTIFICATION_EMAIL,
    update_env_values,
)
from app.db import DB_PATH, get_db
from app.models import Order, OrderItem, OrderStatusLog, User
from app.notifications import send_order_status_update_email, send_test_email
from app.rate_limit import rate_limit

router = APIRouter(prefix="/admin")

_COOKIE_NAME = "admin_session"
_SESSION_MINUTES = 60 * 12  # 12 hours — re-login once a day is fine for this tool
_STATUSES = ["PENDING", "DELIVERED", "CANCELLED"]
_PAGE_SIZES = [10, 20, 50, 100]
_DEFAULT_PAGE_SIZE = 20

# column key -> (header label, sortable Order column, search param name)
_COLUMNS = [
    ("id", "№", Order.id, "q_id"),
    ("created_at", "Дата", Order.created_at, None),
    ("contact_name", "Клиент", Order.contact_name, "q_client"),
    (None, "Товары", None, "q_items"),
    ("delivery_label", "Доставка", Order.delivery_label, "q_delivery"),
    ("payment_label", "Оплата", Order.payment_label, "q_payment"),
    ("total_lei", "Сумма", Order.total_lei, None),
    ("status", "Статус", Order.status, "q_status"),
]

_PAGE_STYLE = """
  body{font-family:-apple-system,Segoe UI,Roboto,Arial,sans-serif;background:#f4f5f7;margin:0;padding:24px;color:#111;}
  table{width:100%;border-collapse:collapse;background:#fff;border-radius:8px;overflow:hidden;}
  th,td{padding:10px 12px;border-bottom:1px solid #eee;text-align:left;font-size:14px;vertical-align:top;}
  th{background:#2563EB;color:#fff;font-weight:600;}
  th a{color:#fff;text-decoration:none;white-space:nowrap;}
  td.filters{background:#f8f9fb;padding:6px 8px;}
  td.filters input,td.filters select{width:100%;box-sizing:border-box;padding:5px 6px;font-size:13px;}
  select{padding:4px 6px;}
  button,.btn{padding:5px 12px;border:none;border-radius:6px;background:#2563EB;color:#fff;cursor:pointer;
    text-decoration:none;display:inline-block;font-size:14px;}
  .btn:hover{background:#1d4ed8;}
  input[type=password]{padding:8px;width:240px;}
  .pw-wrap{position:relative;}
  .pw-wrap input{padding-right:40px !important;box-sizing:border-box;}
  .pw-toggle{position:absolute;right:4px;top:50%;transform:translateY(-50%);background:none;border:none;
    cursor:pointer;color:#2563EB;font-size:12px;padding:4px 6px;}
  .top{display:flex;justify-content:space-between;align-items:center;margin-bottom:16px;}
  a{color:#2563EB;}
  #toast{position:fixed;top:20px;right:20px;max-width:360px;background:#16a34a;color:#fff;padding:12px 18px;
    border-radius:8px;font-size:14px;line-height:1.5;box-shadow:0 4px 12px rgba(0,0,0,.15);
    opacity:0;transform:translateY(-8px);transition:opacity .2s,transform .2s;}
  #toast.show{opacity:1;transform:translateY(0);}
"""

_TOAST_SCRIPT = """
<script>
  const t = document.getElementById('toast');
  if (t) {
    requestAnimationFrame(() => t.classList.add('show'));
    setTimeout(() => t.classList.remove('show'), 4000);
  }
</script>
"""


def _toast_html(message: str) -> str:
    return f'<div id="toast">{message}</div>{_TOAST_SCRIPT}'


_PW_TOGGLE_SCRIPT = """
<script>
  function togglePw(btn) {
    const input = btn.previousElementSibling;
    if (input.type === 'password') {
      input.type = 'text';
      btn.textContent = 'Скрыть';
    } else {
      input.type = 'password';
      btn.textContent = 'Показать';
    }
  }
</script>
"""


def _pw_field(name: str, **attrs) -> str:
    attr_html = "".join(f' {k}="{v}"' for k, v in attrs.items())
    return (
        f'<div class="pw-wrap"><input type="password" name="{name}"{attr_html}>'
        f'<button type="button" class="pw-toggle" onclick="togglePw(this)">Показать</button></div>'
    )


def _admin_nav(active: str) -> str:
    links = [
        ("orders", "/admin/orders", "Заказы"),
        ("users", "/admin/users", "Пользователи"),
        ("logs", "/admin/logs", "Логи"),
        ("system", "/admin/system", "Система"),
    ]
    items = "".join(
        f'<a href="{href}" style="margin-right:16px;{"font-weight:700;" if key == active else ""}">{label}</a>'
        for key, href, label in links
    )
    return f'<div style="margin-bottom:4px;">{items}</div>'


def _build_query(params: dict, **overrides) -> str:
    merged = {**params, **overrides}
    parts = [f"{quote(k)}={quote(str(v))}" for k, v in merged.items() if v not in (None, "")]
    return "&".join(parts)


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
<style>{_PAGE_STYLE}
  .login-wrap{{display:flex;align-items:center;justify-content:center;min-height:100vh;}}
  .login-box{{background:#fff;border-radius:12px;padding:32px;width:280px;box-shadow:0 4px 16px rgba(0,0,0,.08);text-align:center;}}
  .login-box input[type=password]{{width:100%;box-sizing:border-box;margin-bottom:12px;}}
  .login-box button{{width:100%;padding:10px;}}
</style></head><body>
  <div class="login-wrap">
    <div class="login-box">
      <h2>Вход в админку заказов</h2>
      {error_html}
      <form method="post" action="/admin/login">
        {_pw_field("password", placeholder="Пароль", autofocus="")}
        <button type="submit">Войти</button>
      </form>
    </div>
  </div>
  {_PW_TOGGLE_SCRIPT}
</body></html>"""


@router.post("/login")
def login_submit(
    request: Request,
    password: str = Form(...),
    _rate_limit: None = Depends(rate_limit("admin-login", max_attempts=5, window_seconds=300)),
):
    if not ADMIN_PASSWORD or not secrets.compare_digest(password, ADMIN_PASSWORD):
        return RedirectResponse(url="/admin/login?error=1", status_code=303)

    response = RedirectResponse(url="/admin/orders", status_code=303)
    response.set_cookie(
        _COOKIE_NAME,
        _make_admin_session_token(),
        max_age=_SESSION_MINUTES * 60,
        httponly=True,
        samesite="lax",
        secure=request.url.scheme == "https",
    )
    return response


@router.get("/logout")
def logout():
    response = RedirectResponse(url="/admin/login", status_code=303)
    response.delete_cookie(_COOKIE_NAME)
    return response


@router.get("/orders", response_class=HTMLResponse)
def orders_page(
    request: Request,
    saved: int | None = None,
    sort: str = "created_at",
    dir: str = "desc",
    q_id: str = "",
    q_client: str = "",
    q_items: str = "",
    q_delivery: str = "",
    q_payment: str = "",
    q_status: str = "",
    page: int = 1,
    page_size: int = _DEFAULT_PAGE_SIZE,
    db: Session = Depends(get_db),
):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    query = db.query(Order)

    if q_id:
        query = query.filter(cast(Order.id, String).like(f"%{q_id}%"))
    if q_client:
        like = f"%{q_client}%"
        query = query.filter(or_(Order.contact_name.ilike(like), Order.contact_phone.ilike(like)))
    if q_items:
        query = query.filter(Order.items.any(OrderItem.title.ilike(f"%{q_items}%")))
    if q_delivery:
        query = query.filter(Order.delivery_label.ilike(f"%{q_delivery}%"))
    if q_payment:
        query = query.filter(Order.payment_label.ilike(f"%{q_payment}%"))
    if q_status:
        query = query.filter(Order.status == q_status)

    sortable = {key: col for key, _, col, _ in _COLUMNS if key is not None}
    sort_col = sortable.get(sort, Order.created_at)
    dir = "asc" if dir == "asc" else "desc"
    order_expr = sort_col.asc() if dir == "asc" else sort_col.desc()

    if page_size not in _PAGE_SIZES:
        page_size = _DEFAULT_PAGE_SIZE
    total_count = query.count()
    total_pages = max(1, -(-total_count // page_size))  # ceil division
    page = max(1, min(page, total_pages))

    orders = query.order_by(order_expr).offset((page - 1) * page_size).limit(page_size).all()

    shown_from = (page - 1) * page_size + 1 if total_count else 0
    shown_to = min(page * page_size, total_count)

    # Deliberately excludes "page" — any filter/sort change (or a page_size
    # change, via this same dict) should land back on page 1, not whatever
    # page happened to be open before.
    current_params = {
        "q_id": q_id, "q_client": q_client, "q_items": q_items,
        "q_delivery": q_delivery, "q_payment": q_payment, "q_status": q_status,
        "sort": sort, "dir": dir, "page_size": page_size,
    }

    def _header_cell(key, label):
        if key is None:
            return f"<th>{label}</th>"
        next_dir = "asc" if (sort == key and dir == "desc") else "desc"
        arrow = (" ▲" if dir == "asc" else " ▼") if sort == key else ""
        qs = _build_query(current_params, sort=key, dir=next_dir)
        return f'<th><a href="/admin/orders?{qs}">{label}{arrow}</a></th>'

    headers_html = "".join(_header_cell(key, label) for key, label, _, _ in _COLUMNS)

    status_options = "".join(
        f'<option value="{s}"{" selected" if s == q_status else ""}>{s}</option>' for s in _STATUSES
    )
    filter_cells = f"""
      <td class="filters"><input form="searchForm" name="q_id" value="{escape(q_id)}"></td>
      <td class="filters"></td>
      <td class="filters"><input form="searchForm" name="q_client" value="{escape(q_client)}" placeholder="имя/телефон"></td>
      <td class="filters"><input form="searchForm" name="q_items" value="{escape(q_items)}" placeholder="товар"></td>
      <td class="filters"><input form="searchForm" name="q_delivery" value="{escape(q_delivery)}"></td>
      <td class="filters"><input form="searchForm" name="q_payment" value="{escape(q_payment)}"></td>
      <td class="filters"></td>
      <td class="filters">
        <select form="searchForm" name="q_status"><option value="">Все</option>{status_options}</select>
      </td>
    """

    rows = []
    for order in orders:
        items_html = "<br>".join(f"{escape(item.title)} ×{item.quantity}" for item in order.items)
        order_options_html = "".join(
            f'<option value="{s}"{" selected" if s == order.status else ""}>{s}</option>'
            for s in _STATUSES
        )
        delivery_html = escape(order.delivery_label)
        if order.delivery_address:
            delivery_html += f'<br><span style="color:#888;font-size:12px;">{escape(order.delivery_address)}</span>'
        if order.clarify_address_with_operator:
            delivery_html += '<br><span style="color:#2563EB;font-size:12px;">Уточнить адрес по телефону</span>'
        rows.append(f"""
        <tr>
          <td>№{order.id}</td>
          <td>{order.created_at.strftime("%Y-%m-%d %H:%M")}</td>
          <td>{escape(order.contact_name)}<br><a href="tel:{escape(order.contact_phone)}">{escape(order.contact_phone)}</a></td>
          <td>{items_html}</td>
          <td>{delivery_html}</td>
          <td>{escape(order.payment_label)}</td>
          <td>{order.total_lei} Lei</td>
          <td>
            <form method="post" action="/admin/orders/{order.id}/status" style="display:flex;gap:6px;">
              <select name="status">{order_options_html}</select>
              <button type="submit">Сохранить</button>
            </form>
          </td>
        </tr>""")

    toast = ""
    if saved is not None:
        saved_order = next((o for o in orders if o.id == saved), None)
        if saved_order is not None:
            toast = _toast_html(
                f"Заказ №{saved_order.id} обновлён<br>"
                f"Клиент: {escape(saved_order.contact_name)}<br>"
                f"Статус: {saved_order.status} · Сумма: {saved_order.total_lei} Lei"
            )

    no_results_html = (
        '<tr><td colspan="8" style="text-align:center;color:#888;padding:24px;">Ничего не найдено</td></tr>'
        if not orders else ""
    )

    def _page_link(target_page, label):
        disabled = target_page < 1 or target_page > total_pages or target_page == page
        if disabled:
            return f'<span style="color:#bbb;padding:4px 10px;">{label}</span>'
        qs = _build_query(current_params, page=target_page)
        return f'<a href="/admin/orders?{qs}" style="padding:4px 10px;">{label}</a>'

    page_size_options = "".join(
        f'<option value="{s}"{" selected" if s == page_size else ""}>{s} на странице</option>'
        for s in _PAGE_SIZES
    )
    footer_html = f"""
      <div style="display:flex;justify-content:space-between;align-items:center;margin-top:12px;font-size:14px;color:#555;flex-wrap:wrap;gap:8px;">
        <div>Показано {shown_from}–{shown_to} из {total_count}</div>
        <div style="display:flex;align-items:center;gap:4px;">
          {_page_link(page - 1, "← Пред.")}
          <span style="padding:0 8px;">Стр. {page} из {total_pages}</span>
          {_page_link(page + 1, "След. →")}
        </div>
        <div style="display:flex;align-items:center;gap:12px;">
          <select form="searchForm" name="page_size">{page_size_options}</select>
          <a class="btn" href="/admin/orders">Сбросить фильтры</a>
        </div>
      </div>
    """

    return f"""\
<!doctype html><html><head><meta charset="utf-8"><title>Slaider admin — заказы</title>
<style>{_PAGE_STYLE}</style></head><body>
  {toast}
  <div class="top">
    <div>
      {_admin_nav("orders")}
      <h2>Заказы (<span id="orderCount">{total_count}</span>)</h2>
    </div>
    <a href="/admin/logout">Выйти</a>
  </div>
  <form id="searchForm" method="get" action="/admin/orders">
    <input type="hidden" name="sort" value="{escape(sort)}">
    <input type="hidden" name="dir" value="{escape(dir)}">
  </form>
  <table>
    <thead>
      <tr id="headerRow">{headers_html}</tr>
      <tr>{filter_cells}</tr>
    </thead>
    <tbody id="resultsBody">
      {"".join(rows)}
      {no_results_html}
    </tbody>
  </table>
  <div id="paginationBar">{footer_html}</div>
  <script>
    const form = document.getElementById('searchForm');
    let debounceTimer;

    // AJAX swap (not form.submit()) so a full page reload never happens while
    // typing — a reload would destroy and recreate the focused input,
    // dropping both focus and cursor position on every keystroke.
    function applyFilters() {{
      const params = new URLSearchParams(new FormData(form));
      const url = '/admin/orders?' + params.toString();
      fetch(url)
        .then((r) => r.text())
        .then((html) => {{
          const doc = new DOMParser().parseFromString(html, 'text/html');
          document.getElementById('headerRow').innerHTML = doc.getElementById('headerRow').innerHTML;
          document.getElementById('resultsBody').innerHTML = doc.getElementById('resultsBody').innerHTML;
          document.getElementById('orderCount').textContent = doc.getElementById('orderCount').textContent;
          document.getElementById('paginationBar').innerHTML = doc.getElementById('paginationBar').innerHTML;
          history.replaceState(null, '', url);
        }});
    }}

    // Delegated on document (not attached per-element) because #paginationBar
    // — which contains the page_size <select> — gets its innerHTML replaced
    // on every filter update; a directly-attached listener would be thrown
    // away with the old element. Delegation keeps working regardless of
    // when/how the target element entered the DOM.
    document.addEventListener('input', (e) => {{
      if (e.target.matches('[form="searchForm"]') && e.target.tagName !== 'SELECT') {{
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(applyFilters, 400);
      }}
    }});
    document.addEventListener('change', (e) => {{
      if (e.target.matches('[form="searchForm"]')) {{
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(applyFilters, 0);
      }}
    }});
  </script>
</body></html>"""


@router.post("/orders/{order_id}/status")
def update_status(order_id: int, request: Request, status: str = Form(...), db: Session = Depends(get_db)):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    if status not in _STATUSES:
        return RedirectResponse(url="/admin/orders", status_code=303)

    order = db.get(Order, order_id)
    if order is not None and order.status != status:
        order.status = status
        db.add(OrderStatusLog(order_id=order.id, status=status))
        db.commit()

        customer = db.get(User, order.user_id)
        if customer is not None:
            send_order_status_update_email(order, customer.email)

    return RedirectResponse(url=f"/admin/orders?saved={order_id}", status_code=303)


# column key -> (header label, sortable User column, search param name)
_USER_COLUMNS = [
    ("created_at", "Дата регистрации", User.created_at, None),
    ("name", "Имя", User.name, "q_name"),
    ("email", "Email", User.email, "q_email"),
    ("phone", "Телефон", User.phone, "q_phone"),
    (None, "Заказов", None, None),
    ("is_active", "Статус", User.is_active, "q_status"),
    (None, "Действие", None, None),
]


@router.get("/users", response_class=HTMLResponse)
def users_page(
    request: Request,
    saved: str | None = None,
    sort: str = "created_at",
    dir: str = "desc",
    q_name: str = "",
    q_email: str = "",
    q_phone: str = "",
    q_status: str = "",
    page: int = 1,
    page_size: int = _DEFAULT_PAGE_SIZE,
    db: Session = Depends(get_db),
):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    # Orders-per-user, joined in rather than counted per-row — same reasoning
    # as any N+1 avoidance: one query beats one-per-user on a page of 100.
    order_counts = (
        db.query(Order.user_id, func.count(Order.id).label("order_count"))
        .group_by(Order.user_id)
        .subquery()
    )
    query = db.query(User, order_counts.c.order_count).outerjoin(
        order_counts, order_counts.c.user_id == User.id
    )

    if q_name:
        query = query.filter(User.name.ilike(f"%{q_name}%"))
    if q_email:
        query = query.filter(User.email.ilike(f"%{q_email}%"))
    if q_phone:
        query = query.filter(User.phone.ilike(f"%{q_phone}%"))
    if q_status == "active":
        query = query.filter(User.is_active == True)  # noqa: E712
    elif q_status == "inactive":
        query = query.filter(User.is_active == False)  # noqa: E712

    sortable = {key: col for key, _, col, _ in _USER_COLUMNS if key is not None}
    sort_col = sortable.get(sort, User.created_at)
    dir = "asc" if dir == "asc" else "desc"
    order_expr = sort_col.asc() if dir == "asc" else sort_col.desc()

    if page_size not in _PAGE_SIZES:
        page_size = _DEFAULT_PAGE_SIZE
    total_count = query.count()
    total_pages = max(1, -(-total_count // page_size))
    page = max(1, min(page, total_pages))

    rows_raw = (
        query.order_by(order_expr).offset((page - 1) * page_size).limit(page_size).all()
    )

    shown_from = (page - 1) * page_size + 1 if total_count else 0
    shown_to = min(page * page_size, total_count)

    current_params = {
        "q_name": q_name, "q_email": q_email, "q_phone": q_phone, "q_status": q_status,
        "sort": sort, "dir": dir, "page_size": page_size,
    }

    def _header_cell(key, label):
        if key is None:
            return f"<th>{label}</th>"
        next_dir = "asc" if (sort == key and dir == "desc") else "desc"
        arrow = (" ▲" if dir == "asc" else " ▼") if sort == key else ""
        qs = _build_query(current_params, sort=key, dir=next_dir)
        return f'<th><a href="/admin/users?{qs}">{label}{arrow}</a></th>'

    headers_html = "".join(_header_cell(key, label) for key, label, _, _ in _USER_COLUMNS)

    status_options = "".join(
        f'<option value="{v}"{" selected" if v == q_status else ""}>{label}</option>'
        for v, label in (("", "Все"), ("active", "Активен"), ("inactive", "Деактивирован"))
    )
    filter_cells = f"""
      <td class="filters"></td>
      <td class="filters"><input form="searchForm" name="q_name" value="{escape(q_name)}"></td>
      <td class="filters"><input form="searchForm" name="q_email" value="{escape(q_email)}"></td>
      <td class="filters"><input form="searchForm" name="q_phone" value="{escape(q_phone)}"></td>
      <td class="filters"></td>
      <td class="filters">
        <select form="searchForm" name="q_status">{status_options}</select>
      </td>
      <td class="filters"></td>
    """

    rows = []
    for user, order_count in rows_raw:
        status_label = "Активен" if user.is_active else "Деактивирован"
        status_color = "#16a34a" if user.is_active else "#c0392b"
        toggle_label = "Деактивировать" if user.is_active else "Активировать"
        rows.append(f"""
        <tr>
          <td>{user.created_at.strftime("%Y-%m-%d %H:%M")}</td>
          <td>{escape(user.name)}</td>
          <td>{escape(user.email)}</td>
          <td><a href="tel:{escape(user.phone)}">{escape(user.phone)}</a></td>
          <td>{order_count or 0}</td>
          <td style="color:{status_color};font-weight:600;">{status_label}</td>
          <td>
            <form method="post" action="/admin/users/{user.id}/toggle-active">
              <button type="submit">{toggle_label}</button>
            </form>
          </td>
        </tr>""")

    toast = ""
    if saved is not None:
        saved_user = next((u for u, _ in rows_raw if u.id == saved), None)
        if saved_user is not None:
            toast = _toast_html(
                f"Пользователь {escape(saved_user.name)} ({escape(saved_user.email)})<br>"
                f"Статус: {'Активен' if saved_user.is_active else 'Деактивирован'}"
            )

    no_results_html = (
        '<tr><td colspan="7" style="text-align:center;color:#888;padding:24px;">Ничего не найдено</td></tr>'
        if not rows_raw else ""
    )

    def _page_link(target_page, label):
        disabled = target_page < 1 or target_page > total_pages or target_page == page
        if disabled:
            return f'<span style="color:#bbb;padding:4px 10px;">{label}</span>'
        qs = _build_query(current_params, page=target_page)
        return f'<a href="/admin/users?{qs}" style="padding:4px 10px;">{label}</a>'

    page_size_options = "".join(
        f'<option value="{s}"{" selected" if s == page_size else ""}>{s} на странице</option>'
        for s in _PAGE_SIZES
    )
    footer_html = f"""
      <div style="display:flex;justify-content:space-between;align-items:center;margin-top:12px;font-size:14px;color:#555;flex-wrap:wrap;gap:8px;">
        <div>Показано {shown_from}–{shown_to} из {total_count}</div>
        <div style="display:flex;align-items:center;gap:4px;">
          {_page_link(page - 1, "← Пред.")}
          <span style="padding:0 8px;">Стр. {page} из {total_pages}</span>
          {_page_link(page + 1, "След. →")}
        </div>
        <div style="display:flex;align-items:center;gap:12px;">
          <select form="searchForm" name="page_size">{page_size_options}</select>
          <a class="btn" href="/admin/users">Сбросить фильтры</a>
        </div>
      </div>
    """

    return f"""\
<!doctype html><html><head><meta charset="utf-8"><title>Slaider admin — пользователи</title>
<style>{_PAGE_STYLE}</style></head><body>
  {toast}
  <div class="top">
    <div>
      {_admin_nav("users")}
      <h2>Пользователи (<span id="userCount">{total_count}</span>)</h2>
    </div>
    <a href="/admin/logout">Выйти</a>
  </div>
  <form id="searchForm" method="get" action="/admin/users">
    <input type="hidden" name="sort" value="{escape(sort)}">
    <input type="hidden" name="dir" value="{escape(dir)}">
  </form>
  <table>
    <thead>
      <tr id="headerRow">{headers_html}</tr>
      <tr>{filter_cells}</tr>
    </thead>
    <tbody id="resultsBody">
      {"".join(rows)}
      {no_results_html}
    </tbody>
  </table>
  <div id="paginationBar">{footer_html}</div>
  <script>
    const form = document.getElementById('searchForm');
    let debounceTimer;

    function applyFilters() {{
      const params = new URLSearchParams(new FormData(form));
      const url = '/admin/users?' + params.toString();
      fetch(url)
        .then((r) => r.text())
        .then((html) => {{
          const doc = new DOMParser().parseFromString(html, 'text/html');
          document.getElementById('headerRow').innerHTML = doc.getElementById('headerRow').innerHTML;
          document.getElementById('resultsBody').innerHTML = doc.getElementById('resultsBody').innerHTML;
          document.getElementById('userCount').textContent = doc.getElementById('userCount').textContent;
          document.getElementById('paginationBar').innerHTML = doc.getElementById('paginationBar').innerHTML;
          history.replaceState(null, '', url);
        }});
    }}

    document.addEventListener('input', (e) => {{
      if (e.target.matches('[form="searchForm"]') && e.target.tagName !== 'SELECT') {{
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(applyFilters, 400);
      }}
    }});
    document.addEventListener('change', (e) => {{
      if (e.target.matches('[form="searchForm"]')) {{
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(applyFilters, 0);
      }}
    }});
  </script>
</body></html>"""


@router.post("/users/{user_id}/toggle-active")
def toggle_user_active(user_id: str, request: Request, db: Session = Depends(get_db)):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    user = db.get(User, user_id)
    if user is not None:
        user.is_active = not user.is_active
        db.commit()

    return RedirectResponse(url=f"/admin/users?saved={user_id}", status_code=303)


# column key -> (header label, sortable OrderStatusLog column, search param name)
_LOG_COLUMNS = [
    ("created_at", "Когда", OrderStatusLog.created_at, None),
    ("order_id", "Заказ №", OrderStatusLog.order_id, "q_order_id"),
    (None, "Клиент", None, "q_client"),
    (None, "Товары", None, "q_items"),
    ("status", "Статус", OrderStatusLog.status, "q_status"),
    (None, "Доставка", None, "q_delivery"),
]


@router.get("/logs", response_class=HTMLResponse)
def logs_page(
    request: Request,
    sort: str = "created_at",
    dir: str = "desc",
    q_order_id: str = "",
    q_client: str = "",
    q_items: str = "",
    q_status: str = "",
    q_delivery: str = "",
    page: int = 1,
    page_size: int = _DEFAULT_PAGE_SIZE,
    db: Session = Depends(get_db),
):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    # One row per status change (incl. the initial PENDING row written at
    # creation, see OrderStatusLog's docstring) — joined to Order for the
    # client/items/delivery details, which the log table itself doesn't
    # snapshot since those don't change between an order's status changes.
    query = db.query(OrderStatusLog).join(Order, Order.id == OrderStatusLog.order_id)

    if q_order_id:
        query = query.filter(cast(OrderStatusLog.order_id, String).like(f"%{q_order_id}%"))
    if q_client:
        like = f"%{q_client}%"
        query = query.filter(or_(Order.contact_name.ilike(like), Order.contact_phone.ilike(like)))
    if q_items:
        query = query.filter(Order.items.any(OrderItem.title.ilike(f"%{q_items}%")))
    if q_status:
        query = query.filter(OrderStatusLog.status == q_status)
    if q_delivery:
        query = query.filter(Order.delivery_label.ilike(f"%{q_delivery}%"))

    sortable = {key: col for key, _, col, _ in _LOG_COLUMNS if key is not None}
    sort_col = sortable.get(sort, OrderStatusLog.created_at)
    dir = "asc" if dir == "asc" else "desc"
    order_expr = sort_col.asc() if dir == "asc" else sort_col.desc()

    if page_size not in _PAGE_SIZES:
        page_size = _DEFAULT_PAGE_SIZE
    total_count = query.count()
    total_pages = max(1, -(-total_count // page_size))
    page = max(1, min(page, total_pages))

    logs = query.order_by(order_expr).offset((page - 1) * page_size).limit(page_size).all()

    shown_from = (page - 1) * page_size + 1 if total_count else 0
    shown_to = min(page * page_size, total_count)

    current_params = {
        "q_order_id": q_order_id, "q_client": q_client, "q_items": q_items,
        "q_status": q_status, "q_delivery": q_delivery,
        "sort": sort, "dir": dir, "page_size": page_size,
    }

    def _header_cell(key, label):
        if key is None:
            return f"<th>{label}</th>"
        next_dir = "asc" if (sort == key and dir == "desc") else "desc"
        arrow = (" ▲" if dir == "asc" else " ▼") if sort == key else ""
        qs = _build_query(current_params, sort=key, dir=next_dir)
        return f'<th><a href="/admin/logs?{qs}">{label}{arrow}</a></th>'

    headers_html = "".join(_header_cell(key, label) for key, label, _, _ in _LOG_COLUMNS)

    status_options = "".join(
        f'<option value="{s}"{" selected" if s == q_status else ""}>{s}</option>' for s in _STATUSES
    )
    filter_cells = f"""
      <td class="filters"></td>
      <td class="filters"><input form="searchForm" name="q_order_id" value="{escape(q_order_id)}"></td>
      <td class="filters"><input form="searchForm" name="q_client" value="{escape(q_client)}" placeholder="имя/телефон"></td>
      <td class="filters"><input form="searchForm" name="q_items" value="{escape(q_items)}" placeholder="товар"></td>
      <td class="filters">
        <select form="searchForm" name="q_status"><option value="">Все</option>{status_options}</select>
      </td>
      <td class="filters"><input form="searchForm" name="q_delivery" value="{escape(q_delivery)}"></td>
    """

    rows = []
    for log in logs:
        order = log.order
        items_html = "<br>".join(f"{escape(item.title)} ×{item.quantity}" for item in order.items)
        delivery_html = escape(order.delivery_label)
        if order.delivery_address:
            delivery_html += f'<br><span style="color:#888;font-size:12px;">{escape(order.delivery_address)}</span>'
        if order.clarify_address_with_operator:
            delivery_html += '<br><span style="color:#2563EB;font-size:12px;">Уточнить адрес по телефону</span>'
        rows.append(f"""
        <tr>
          <td>{log.created_at.strftime("%Y-%m-%d %H:%M")}</td>
          <td><a href="/admin/orders?q_id={order.id}">№{order.id}</a></td>
          <td>{escape(order.contact_name)}<br><a href="tel:{escape(order.contact_phone)}">{escape(order.contact_phone)}</a></td>
          <td>{items_html}</td>
          <td>{escape(log.status)}</td>
          <td>{delivery_html}</td>
        </tr>""")

    no_results_html = (
        '<tr><td colspan="6" style="text-align:center;color:#888;padding:24px;">Ничего не найдено</td></tr>'
        if not logs else ""
    )

    def _page_link(target_page, label):
        disabled = target_page < 1 or target_page > total_pages or target_page == page
        if disabled:
            return f'<span style="color:#bbb;padding:4px 10px;">{label}</span>'
        qs = _build_query(current_params, page=target_page)
        return f'<a href="/admin/logs?{qs}" style="padding:4px 10px;">{label}</a>'

    page_size_options = "".join(
        f'<option value="{s}"{" selected" if s == page_size else ""}>{s} на странице</option>'
        for s in _PAGE_SIZES
    )
    footer_html = f"""
      <div style="display:flex;justify-content:space-between;align-items:center;margin-top:12px;font-size:14px;color:#555;flex-wrap:wrap;gap:8px;">
        <div>Показано {shown_from}–{shown_to} из {total_count}</div>
        <div style="display:flex;align-items:center;gap:4px;">
          {_page_link(page - 1, "← Пред.")}
          <span style="padding:0 8px;">Стр. {page} из {total_pages}</span>
          {_page_link(page + 1, "След. →")}
        </div>
        <div style="display:flex;align-items:center;gap:12px;">
          <select form="searchForm" name="page_size">{page_size_options}</select>
          <a class="btn" href="/admin/logs">Сбросить фильтры</a>
        </div>
      </div>
    """

    return f"""\
<!doctype html><html><head><meta charset="utf-8"><title>Slaider admin — логи</title>
<style>{_PAGE_STYLE}</style></head><body>
  <div class="top">
    <div>
      {_admin_nav("logs")}
      <h2>Логи заказов (<span id="logCount">{total_count}</span>)</h2>
    </div>
    <a href="/admin/logout">Выйти</a>
  </div>
  <form id="searchForm" method="get" action="/admin/logs">
    <input type="hidden" name="sort" value="{escape(sort)}">
    <input type="hidden" name="dir" value="{escape(dir)}">
  </form>
  <table>
    <thead>
      <tr id="headerRow">{headers_html}</tr>
      <tr>{filter_cells}</tr>
    </thead>
    <tbody id="resultsBody">
      {"".join(rows)}
      {no_results_html}
    </tbody>
  </table>
  <div id="paginationBar">{footer_html}</div>
  <script>
    const form = document.getElementById('searchForm');
    let debounceTimer;

    function applyFilters() {{
      const params = new URLSearchParams(new FormData(form));
      const url = '/admin/logs?' + params.toString();
      fetch(url)
        .then((r) => r.text())
        .then((html) => {{
          const doc = new DOMParser().parseFromString(html, 'text/html');
          document.getElementById('headerRow').innerHTML = doc.getElementById('headerRow').innerHTML;
          document.getElementById('resultsBody').innerHTML = doc.getElementById('resultsBody').innerHTML;
          document.getElementById('logCount').textContent = doc.getElementById('logCount').textContent;
          document.getElementById('paginationBar').innerHTML = doc.getElementById('paginationBar').innerHTML;
          history.replaceState(null, '', url);
        }});
    }}

    document.addEventListener('input', (e) => {{
      if (e.target.matches('[form="searchForm"]') && e.target.tagName !== 'SELECT') {{
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(applyFilters, 400);
      }}
    }});
    document.addEventListener('change', (e) => {{
      if (e.target.matches('[form="searchForm"]')) {{
        clearTimeout(debounceTimer);
        debounceTimer = setTimeout(applyFilters, 0);
      }}
    }});
  </script>
</body></html>"""


# === Система: пароль, email-настройки, синхронизация каталога, перезапуск,
# архивы БД (2026-12-08) ===

_BACKEND_DIR = Path(__file__).resolve().parent.parent
_BACKUP_NAME_RE = re.compile(r"^catalog\.db\.bak\.[A-Za-z0-9_]+$")

# In-memory only (one operator, one process) — survives until a restart, which
# is fine since a restart is exactly when a running sync would be interrupted
# anyway.
_sync_status: dict = {"running": False, "started_at": None, "finished_at": None, "returncode": None, "output": ""}
_sync_lock = threading.Lock()


def _run_sync_subprocess() -> None:
    with _sync_lock:
        _sync_status.update(running=True, started_at=datetime.now(timezone.utc), finished_at=None, returncode=None, output="")
    try:
        result = subprocess.run(
            ["./run_sync.sh"],
            cwd=_BACKEND_DIR,
            capture_output=True,
            text=True,
            timeout=1800,
        )
        output, returncode = (result.stdout + result.stderr), result.returncode
    except Exception as exc:  # noqa: BLE001 — surfaced to the admin as the log output, not raised
        output, returncode = f"Ошибка запуска run_sync.sh: {exc}", -1
    with _sync_lock:
        _sync_status.update(running=False, finished_at=datetime.now(timezone.utc), returncode=returncode, output=output[-20000:])


def _delayed_exit() -> None:
    # Gives the current HTTP response time to flush before the process dies.
    # os._exit (not sys.exit/raise SystemExit) skips Python's normal cleanup
    # and atexit handlers entirely — intentional, this is meant to look like
    # a crash to systemd so Restart=on-failure actually fires (a clean exit(0)
    # would not trigger it). See knowledge/.../Прод-деплой for why no sudo/
    # systemctl call is used instead.
    time.sleep(0.7)
    os._exit(1)


def _list_backups() -> list[Path]:
    return sorted(_BACKEND_DIR.glob("catalog.db.bak.*"), key=lambda p: p.stat().st_mtime, reverse=True)


def _format_size(num_bytes: int) -> str:
    if num_bytes >= 1024 * 1024:
        return f"{num_bytes / (1024 * 1024):.1f} МБ"
    return f"{num_bytes / 1024:.0f} КБ"


_BACKUP_PAGE_SIZE = 10


@router.get("/system", response_class=HTMLResponse)
def system_page(request: Request, toast: str | None = None, backup_page: int = 1):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    with _sync_lock:
        sync = dict(_sync_status)

    if sync["running"]:
        sync_state_html = '<span style="color:#2563EB;font-weight:600;">Выполняется…</span>'
    elif sync["finished_at"] is None:
        sync_state_html = '<span style="color:#888;">Ещё не запускалась</span>'
    elif sync["returncode"] == 0:
        sync_state_html = (
            f'<span style="color:#16a34a;font-weight:600;">Успешно</span> '
            f'· завершена {sync["finished_at"].strftime("%Y-%m-%d %H:%M:%S")}'
        )
    else:
        sync_state_html = (
            f'<span style="color:#c0392b;font-weight:600;">Ошибка (код {sync["returncode"]})</span> '
            f'· завершена {sync["finished_at"].strftime("%Y-%m-%d %H:%M:%S")}'
        )
    sync_output_html = (
        f'<pre style="background:#111;color:#ddd;padding:12px;border-radius:8px;overflow:auto;'
        f'max-height:300px;font-size:12px;margin-top:8px;">{escape(sync["output"])}</pre>'
        if sync["output"] else ""
    )

    backups_all = _list_backups()
    total_backups = len(backups_all)
    total_backup_pages = max(1, -(-total_backups // _BACKUP_PAGE_SIZE))
    backup_page = max(1, min(backup_page, total_backup_pages))
    backups = backups_all[(backup_page - 1) * _BACKUP_PAGE_SIZE : backup_page * _BACKUP_PAGE_SIZE]
    shown_from = (backup_page - 1) * _BACKUP_PAGE_SIZE + 1 if total_backups else 0
    shown_to = min(backup_page * _BACKUP_PAGE_SIZE, total_backups)

    def _backup_page_link(target_page: int, label: str) -> str:
        disabled = target_page < 1 or target_page > total_backup_pages or target_page == backup_page
        if disabled:
            return f'<span style="color:#bbb;padding:4px 10px;">{label}</span>'
        return (
            f'<a href="javascript:void(0)" onclick="loadBackupsPage({target_page})" '
            f'style="padding:4px 10px;">{label}</a>'
        )

    backup_pager_html = f"""
      <div id="backupsPager" style="display:flex;justify-content:space-between;align-items:center;margin-top:8px;font-size:14px;color:#555;">
        <div>Показано {shown_from}–{shown_to} из {total_backups}</div>
        <div>
          {_backup_page_link(backup_page - 1, "← Пред.")}
          <span style="padding:0 8px;">Стр. {backup_page} из {total_backup_pages}</span>
          {_backup_page_link(backup_page + 1, "След. →")}
        </div>
      </div>
    """

    backup_rows = "".join(
        f"""
        <tr>
          <td>{escape(p.name)}</td>
          <td>{datetime.fromtimestamp(p.stat().st_mtime).strftime("%Y-%m-%d %H:%M:%S")}</td>
          <td>{_format_size(p.stat().st_size)}</td>
          <td style="display:flex;gap:8px;">
            <a class="btn" href="/admin/system/backups/{quote(p.name)}/download">Скачать</a>
            <form onsubmit="return deleteBackup(event, '{quote(p.name)}', '{escape(p.name)}');">
              <button type="submit" style="background:#c0392b;">Удалить</button>
            </form>
          </td>
        </tr>"""
        for p in backups
    )
    if not backups:
        backup_rows = '<tr><td colspan="4" style="text-align:center;color:#888;padding:16px;">Архивов пока нет</td></tr>'

    toast_html = _toast_html(escape(toast)) if toast else ""

    return f"""\
<!doctype html><html><head><meta charset="utf-8"><title>Slaider admin — система</title>
<style>{_PAGE_STYLE}
  .card{{background:#fff;border-radius:8px;padding:20px;margin-bottom:20px;}}
  .card h3{{margin-top:0;}}
  .card label{{display:block;margin-bottom:12px;font-size:13px;color:#111;}}
  .card input{{width:100%;box-sizing:border-box;padding:7px 8px;margin-top:4px;font-size:14px;}}
  .card .row{{display:flex;gap:12px;}}
  .card .row > label{{flex:1;}}
  .hint{{color:#111;font-size:12px;margin-top:-8px;margin-bottom:12px;}}
  table.backups td{{vertical-align:middle;}}
</style></head><body>
  {toast_html}
  <div class="top">
    <div>
      {_admin_nav("system")}
      <h2>Система</h2>
    </div>
    <a href="/admin/logout">Выйти</a>
  </div>

  <div class="card">
    <h3>Пароль админки</h3>
    <form method="post" action="/admin/system/password" style="max-width:420px;">
      <div class="row">
        <label>Новый пароль{_pw_field("new_password", minlength="8", required="")}</label>
        <label>Повторите пароль{_pw_field("confirm_password", minlength="8", required="")}</label>
      </div>
      <div class="hint">Применится после перезапуска backend'а (кнопка ниже).</div>
      <button type="submit" class="btn">Сохранить пароль</button>
    </form>
  </div>

  <div class="card">
    <h3>Email-уведомления</h3>
    <form method="post" action="/admin/system/email" style="max-width:520px;">
      <label>Email магазина (куда приходят уведомления о заказах)
        <input type="email" name="store_notification_email" value="{escape(STORE_NOTIFICATION_EMAIL or "")}">
      </label>
      <div class="row">
        <label>SMTP host<input type="text" name="smtp_host" value="{escape(SMTP_HOST or "")}"></label>
        <label>SMTP port<input type="text" name="smtp_port" value="{escape(str(SMTP_PORT) if SMTP_PORT else "")}"></label>
      </div>
      <label>SMTP логин (email отправителя)
        <input type="text" name="smtp_username" value="{escape(SMTP_USERNAME or "")}">
      </label>
      <label>SMTP пароль (app password) — оставьте пустым, чтобы не менять
        {_pw_field("smtp_password", placeholder="••••••••")}
      </label>
      <label>Отправитель (From) — по умолчанию совпадает с SMTP-логином
        <input type="text" name="smtp_from" value="{escape(SMTP_FROM or "")}">
      </label>
      <div class="hint">Применится после перезапуска backend'а.</div>
      <button type="submit" class="btn">Сохранить настройки email</button>
    </form>
    <form method="post" action="/admin/system/email/test" style="margin-top:12px;max-width:520px;display:flex;gap:8px;align-items:flex-end;">
      <label style="flex:1;margin-bottom:0;">Отправить тестовое письмо на
        <input type="email" name="test_recipient" required placeholder="you@example.com">
      </label>
      <button type="submit" class="btn">Отправить</button>
    </form>
    <div class="hint" style="margin-top:8px;">Тест использует настройки, уже применённые в текущем процессе (не несохранённые/неперезапущенные изменения выше).</div>
  </div>

  <div class="card">
    <h3>Синхронизация каталога с CS-Cart</h3>
    <p id="syncState">{sync_state_html}</p>
    <div id="syncOutput">{sync_output_html}</div>
    <form id="syncForm" method="post" action="/admin/system/sync" style="margin-top:12px;" onsubmit="return submitSync(event)">
      <button type="submit" id="syncButton" class="btn" {"disabled" if sync["running"] else ""}>Запустить синхронизацию</button>
    </form>
    <div class="hint" style="margin-top:8px;">Запускает run_sync.sh (бэкапит catalog.db, затем тянет свежие категории/товары/цены из CS-Cart). Может занять несколько минут.</div>
  </div>

  <div class="card">
    <h3>Перезапуск backend</h3>
    <form method="post" action="/admin/system/restart"
          onsubmit="return confirm('Перезапустить backend сейчас? Приложение будет недоступно несколько секунд.');">
      <button type="submit" class="btn" style="background:#c0392b;">Перезапустить backend</button>
    </form>
    <div class="hint" style="margin-top:8px;">На проде поднимется сам (systemd). При локальном запуске без systemd процесс просто остановится — придётся запускать uvicorn заново руками.</div>
  </div>

  <div class="card">
    <h3>Архивы базы (catalog.db.bak.*)</h3>
    <form method="post" action="/admin/system/backups/create" style="margin-bottom:12px;">
      <button type="submit" class="btn">Создать бэкап сейчас</button>
    </form>
    <table class="backups">
      <thead><tr><th>Файл</th><th>Дата</th><th>Размер</th><th>Действия</th></tr></thead>
      <tbody id="backupsBody">{backup_rows}</tbody>
    </table>
    {backup_pager_html}
  </div>
  <script>
    function submitSync(event) {{
      event.preventDefault();
      fetch('/admin/system/sync', {{method: 'POST'}}).then(() => pollSync());
      return false;
    }}

    function pollSync() {{
      fetch('/admin/system')
        .then((r) => r.text())
        .then((html) => {{
          const doc = new DOMParser().parseFromString(html, 'text/html');
          document.getElementById('syncState').innerHTML = doc.getElementById('syncState').innerHTML;
          document.getElementById('syncOutput').innerHTML = doc.getElementById('syncOutput').innerHTML;
          const running = doc.getElementById('syncButton').disabled;
          document.getElementById('syncButton').disabled = running;
          if (running) {{
            setTimeout(pollSync, 2000);
          }}
        }});
    }}

    if (document.getElementById('syncButton').disabled) {{
      pollSync();
    }}

    let currentBackupPage = {backup_page};
    let backupsRequestToken = 0;

    function loadBackupsPage(page) {{
      const token = ++backupsRequestToken;
      fetch('/admin/system?backup_page=' + page)
        .then((r) => r.text())
        .then((html) => {{
          if (token !== backupsRequestToken) {{
            return; // a newer request started after this one — discard stale result
          }}
          const doc = new DOMParser().parseFromString(html, 'text/html');
          document.getElementById('backupsBody').innerHTML = doc.getElementById('backupsBody').innerHTML;
          document.getElementById('backupsPager').innerHTML = doc.getElementById('backupsPager').innerHTML;
          history.replaceState(null, '', '/admin/system?backup_page=' + page);
          currentBackupPage = page;
        }});
    }}

    function deleteBackup(event, encodedName, displayName) {{
      event.preventDefault();
      if (confirm('Удалить архив ' + displayName + '? Это необратимо.')) {{
        fetch('/admin/system/backups/' + encodedName + '/delete', {{method: 'POST'}})
          .then(() => loadBackupsPage(currentBackupPage));
      }}
      return false;
    }}
  </script>
  {_PW_TOGGLE_SCRIPT}
</body></html>"""


@router.post("/system/password")
def change_admin_password(
    request: Request,
    new_password: str = Form(...),
    confirm_password: str = Form(...),
):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    if len(new_password) < 8 or new_password != confirm_password:
        return RedirectResponse(
            url="/admin/system?toast=" + quote("Пароли не совпадают или короче 8 символов — не сохранено"),
            status_code=303,
        )

    update_env_values({"ADMIN_PASSWORD": new_password})
    return RedirectResponse(
        url="/admin/system?toast=" + quote("Пароль сохранён в .env — нажмите «Перезапустить backend», чтобы применить"),
        status_code=303,
    )


@router.post("/system/email")
def update_email_settings(
    request: Request,
    store_notification_email: str = Form(""),
    smtp_host: str = Form(""),
    smtp_port: str = Form(""),
    smtp_username: str = Form(""),
    smtp_password: str = Form(""),
    smtp_from: str = Form(""),
):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    values = {
        "STORE_NOTIFICATION_EMAIL": store_notification_email.strip(),
        "SMTP_HOST": smtp_host.strip(),
        "SMTP_PORT": smtp_port.strip(),
        "SMTP_USERNAME": smtp_username.strip(),
        "SMTP_FROM": smtp_from.strip(),
    }
    if smtp_password:
        values["SMTP_PASSWORD"] = smtp_password
    update_env_values(values)
    return RedirectResponse(
        url="/admin/system?toast=" + quote("Настройки email сохранены в .env — нажмите «Перезапустить backend», чтобы применить"),
        status_code=303,
    )


@router.post("/system/email/test")
def send_test_email_route(request: Request, test_recipient: str = Form(...)):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    ok = send_test_email(test_recipient)
    message = f"Тестовое письмо отправлено на {test_recipient}" if ok else "Не удалось отправить — проверьте SMTP_* в .env и логи"
    return RedirectResponse(url="/admin/system?toast=" + quote(message), status_code=303)


@router.post("/system/sync")
def trigger_sync(request: Request):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    with _sync_lock:
        already_running = _sync_status["running"]
    if not already_running:
        threading.Thread(target=_run_sync_subprocess, daemon=True).start()
        message = "Синхронизация запущена"
    else:
        message = "Синхронизация уже выполняется"
    return RedirectResponse(url="/admin/system?toast=" + quote(message), status_code=303)


@router.post("/system/restart")
def restart_backend(request: Request, background_tasks: BackgroundTasks):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    background_tasks.add_task(_delayed_exit)
    return HTMLResponse(f"""\
<!doctype html><html><head><meta charset="utf-8"><title>Slaider admin — перезапуск</title>
<style>{_PAGE_STYLE}</style></head><body>
  <div class="login-wrap" style="display:flex;align-items:center;justify-content:center;min-height:100vh;">
    <div class="login-box" style="background:#fff;border-radius:12px;padding:32px;text-align:center;box-shadow:0 4px 16px rgba(0,0,0,.08);">
      <h2>Backend перезапускается…</h2>
      <p>Страница обновится автоматически через несколько секунд.</p>
    </div>
  </div>
  <script>setTimeout(() => location.href = '/admin/system', 5000);</script>
</body></html>""")


@router.post("/system/backups/create")
def create_backup_now(request: Request):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    if not DB_PATH.exists():
        return RedirectResponse(url="/admin/system?toast=" + quote("catalog.db не найден"), status_code=303)

    timestamp = datetime.now().strftime("%Y%m%d_%H%M%S")
    dest = _BACKEND_DIR / f"catalog.db.bak.{timestamp}_manual"
    shutil.copy2(DB_PATH, dest)
    return RedirectResponse(url="/admin/system?toast=" + quote(f"Бэкап создан: {dest.name}"), status_code=303)


@router.get("/system/backups/{name}/download")
def download_backup(name: str, request: Request):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    if not _BACKUP_NAME_RE.match(name):
        raise HTTPException(status_code=404)
    path = _BACKEND_DIR / name
    if not path.is_file():
        raise HTTPException(status_code=404)
    return FileResponse(path, filename=name, media_type="application/octet-stream")


@router.post("/system/backups/{name}/delete")
def delete_backup(name: str, request: Request):
    redirect = _require_admin(request)
    if redirect is not None:
        return redirect

    if not _BACKUP_NAME_RE.match(name):
        raise HTTPException(status_code=404)
    path = _BACKEND_DIR / name
    path.unlink(missing_ok=True)
    return RedirectResponse(url="/admin/system?toast=" + quote(f"Архив {name} удалён"), status_code=303)
