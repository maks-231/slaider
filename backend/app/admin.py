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
from urllib.parse import quote

import jwt
from fastapi import APIRouter, Depends, Form, Request
from fastapi.responses import HTMLResponse, RedirectResponse
from sqlalchemy import String, cast, or_
from sqlalchemy.orm import Session

from app.config import ADMIN_PASSWORD, JWT_ALGORITHM, JWT_SECRET_KEY
from app.db import get_db
from app.models import Order, OrderItem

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
    <h2>Заказы (<span id="orderCount">{total_count}</span>)</h2>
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
    if order is not None:
        order.status = status
        db.commit()

    return RedirectResponse(url=f"/admin/orders?saved={order_id}", status_code=303)
