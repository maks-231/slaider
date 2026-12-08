"""Scraper and app configuration.

Category mapping is a deliberate scope decision for Phase 2: the Android app's
6 hardcoded categories from Phase 1 (see app/data/sample/SampleCatalog.kt) are
mapped to the closest real slaider.md category paths, found by manually
inspecting the live site's navigation. The real site's taxonomy is much
deeper/messier than these 6 buckets (hundreds of nested subcategories), so
this is a representative slice, not the full site.
"""

import os
from pathlib import Path

from dotenv import load_dotenv

# Absolute path, not relative to cwd — the admin panel's settings editor
# (app/admin.py) needs to find/rewrite this same file regardless of whether
# uvicorn was launched from backend/ (local dev) or a systemd WorkingDirectory
# (prod, see knowledge/.../Прод-деплой).
ENV_PATH = Path(__file__).resolve().parent.parent / ".env"

load_dotenv(ENV_PATH)


def update_env_values(values: dict[str, str]) -> None:
    """Rewrites backend/.env in place, updating/adding the given KEY=VALUE
    pairs while leaving every other line (including comments) untouched.
    Used by the admin settings panel (ADMIN_PASSWORD, SMTP_*,
    STORE_NOTIFICATION_EMAIL) — changes here take effect only after the
    backend process restarts (config.py reads .env once, at import time),
    which the admin panel's Restart button handles as a separate, explicit
    step, not implicitly.
    """
    lines = ENV_PATH.read_text().splitlines() if ENV_PATH.exists() else []
    remaining = dict(values)
    for i, line in enumerate(lines):
        stripped = line.strip()
        if not stripped or stripped.startswith("#") or "=" not in stripped:
            continue
        key = stripped.split("=", 1)[0].strip()
        if key in remaining:
            lines[i] = f"{key}={remaining.pop(key)}"
    for key, value in remaining.items():
        lines.append(f"{key}={value}")

    tmp_path = ENV_PATH.with_name(ENV_PATH.name + ".tmp")
    tmp_path.write_text("\n".join(lines) + "\n")
    tmp_path.replace(ENV_PATH)

# No fallback — must be set in .env.
JWT_SECRET_KEY = os.getenv("JWT_SECRET_KEY")
JWT_ALGORITHM = os.getenv("JWT_ALGORITHM", "HS256")
# 30 days by default — no refresh token flow yet (Phase 3a scope).
JWT_EXPIRE_MINUTES = int(os.getenv("JWT_EXPIRE_MINUTES", str(60 * 24 * 30)))

# Single shared password for the /admin/orders panel (view orders, set
# status) — not a per-user account, just one password for whoever at the
# store needs to use it. No default — the panel refuses to boot its login
# check without this set, see admin.py.
ADMIN_PASSWORD = os.getenv("ADMIN_PASSWORD")

BASE_URL = os.getenv("BASE_URL", "https://slaider.md")
USER_AGENT = os.getenv(
    "USER_AGENT", "Mozilla/5.0 (compatible; SlaiderAppScraper/0.1; +https://slaider.md)"
)

# Be a polite scraper: robots.txt doesn't disallow catalog pages, but we still
# throttle requests rather than hammering the site.
REQUEST_DELAY_SECONDS = float(os.getenv("REQUEST_DELAY_SECONDS", "0.4"))
REQUEST_TIMEOUT_SECONDS = float(os.getenv("REQUEST_TIMEOUT_SECONDS", "15.0"))

# Direct read-only connection to the real CS-Cart MySQL database (replaces the
# HTML scraper — see app/sync/). No defaults here on purpose — host/port/user/
# password/dbname (including the local Docker test copy's own credentials)
# live in .env only, never hardcoded in committed source.
CSCART_DB_HOST = os.getenv("CSCART_DB_HOST")
CSCART_DB_PORT = int(os.getenv("CSCART_DB_PORT", "0")) or None
CSCART_DB_USER = os.getenv("CSCART_DB_USER")
CSCART_DB_PASSWORD = os.getenv("CSCART_DB_PASSWORD")
CSCART_DB_NAME = os.getenv("CSCART_DB_NAME")

# Base URL used to build product image links from the image_path stored in
# cscart_images (e.g. "0000017847.jpeg" -> "{base}/images/detailed/0/0000017847.jpeg").
# No default — must be set in .env. As of 2026-11-28 points at the real live
# site (slaider.md serves these same /images/detailed/0/<file> paths publicly
# over HTTPS) — works from any network, not just LAN, and doesn't depend on
# this backend or the local docker test copy being up. main.py's own
# /images/detailed static mount (reading CSCART_IMAGES_DIR off disk) is kept
# as a fallback in case the real site's images ever become unreachable.
CSCART_PUBLIC_BASE_URL = os.getenv("CSCART_PUBLIC_BASE_URL")

# Local filesystem path to the CS-Cart "detailed" images directory (the same
# machine as this backend — no network hop needed). Backing store for both the
# /images/detailed static mount (main.py) and the order-email inline image
# embedding (notifications.py), which reads bytes straight off disk instead of
# over HTTP. No default — must be set in .env.
CSCART_IMAGES_DIR = os.getenv("CSCART_IMAGES_DIR")

# Order notification email (Phase 3c gap, closed 2026-11-18): sent to the
# store's inbox whenever a new Order is created. SMTP_USERNAME/PASSWORD are
# intentionally left unset by default — the server still boots and order
# creation still succeeds without them, it just skips sending (logged, not
# raised) until real credentials are put in .env.
SMTP_HOST = os.getenv("SMTP_HOST")
SMTP_PORT = int(os.getenv("SMTP_PORT", "0")) or None
SMTP_USERNAME = os.getenv("SMTP_USERNAME")
# Gmail app passwords are displayed as "xxxx xxxx xxxx xxxx" for readability;
# strip spaces so a literal copy-paste into .env still authenticates.
_smtp_password_raw = os.getenv("SMTP_PASSWORD")
SMTP_PASSWORD = _smtp_password_raw.replace(" ", "") if _smtp_password_raw else None
SMTP_FROM = os.getenv("SMTP_FROM", SMTP_USERNAME)
STORE_NOTIFICATION_EMAIL = os.getenv("STORE_NOTIFICATION_EMAIL")

# Push notifications (order status changes, Phase 4) via Firebase Cloud
# Messaging. Path to the Firebase service-account JSON key (Firebase Console
# -> Project Settings -> Service Accounts -> Generate new private key). No
# default — same "skip and log, never raise" posture as SMTP above if unset.
FIREBASE_CREDENTIALS_PATH = os.getenv("FIREBASE_CREDENTIALS_PATH")

# Safety net so a single huge real category (e.g. "компьютеры и
# комплектующие" has 200+ products across all its sub-parts) can't make a
# scrape run unbounded. Generous enough to give the app a real, varied
# catalog without a multi-thousand-product crawl.
MAX_PRODUCTS_PER_SEED_PATH = 100

# app category id -> (title, icon, [real site category paths to crawl])
# icon values match md.slaider.app.data.model.CategoryIcon on the Android side.
# "title_ro" (added 2026-11-30, Romanian catalog support) is a hand-translated
# draft, same "not legal/professional review, flag as draft" caveat as
# TermsScreen's copy — these are simple technical terms so the risk is low,
# but worth a native-speaker pass before this is treated as final. Written
# into CategoryTranslation(lang_code="ro") by app/sync/run.py; RU stays on
# "title" above, used directly, no translation table needed for it.
CATEGORY_MAP: dict[str, dict] = {
    "laptops": {
        "title": "Ноутбуки",
        "title_ro": "Laptopuri",
        "icon": "LAPTOPS",
        "paths": [
            "noutbuki/acer",
            "noutbuki/asus",
            "noutbuki/dell",
            "noutbuki/hewlet-pacard",
            "noutbuki/lenovo",
            "noutbuki/lg-ru",
            "noutbuki/msi-ru",
            "noutbuki/samsung-ru",
        ],
    },
    "desktops": {
        "title": "Компьютеры",
        "title_ro": "Calculatoare",
        "icon": "DESKTOPS",
        # Was "kompyutery-i-komplektuyuschie" — that slug actually resolves to
        # "Комплектующие к компьютерам" (RAM/HDD/motherboards/GPUs/etc, 1141
        # products), not desktop PCs. The real desktop/all-in-one category is
        # nested under it at this path (confirmed against a live DB dump from
        # the client, 2026-11).
        "paths": ["kompyutery-i-komplektuyuschie/kompyutery/monobloki"],
    },
    "networking": {
        "title": "Сети",
        "title_ro": "Rețele",
        "icon": "NETWORKING",
        "paths": ["setevoe-oborudovanie"],
    },
    "appliances": {
        "title": "Бытовая техника",
        "title_ro": "Electrocasnice",
        "icon": "APPLIANCES",
        "paths": ["mda-krupnobytovaya-tehnika", "sda-melkobytovaya-tehnika"],
    },
    "surveillance": {
        "title": "Видеонаблюдение",
        "title_ro": "Supraveghere video",
        "icon": "SURVEILLANCE",
        "paths": ["novinki/ezviz-kamery-dlya-doma"],
    },
    "audio": {
        "title": "Аудиотехника",
        "title_ro": "Audio",
        "icon": "AUDIO",
        "paths": [
            "audio-tehnika-gadzhety/naushniki",
            "audio-tehnika-gadzhety/naushniki/bluetooth",
            "audio-tehnika-gadzhety/kolonki",
        ],
    },
    # Added 2026-11-19 (user decision: cover every real top-level category,
    # not just the original Phase 2 representative slice) — see
    # app/sync/category_map.py's CATEGORY_ROOTS for the real category_id each
    # one resolves to. "paths" is left empty: these were never scraped by the
    # old HTML scraper (app/scraper/), which is an unused fallback at this
    # point anyway — only app/sync/ (direct DB read) populates them.
    "components": {"title": "Комплектующие", "title_ro": "Componente", "icon": "COMPONENTS", "paths": []},
    "accessories": {"title": "Аксессуары", "title_ro": "Accesorii", "icon": "ACCESSORIES", "paths": []},
    "peripherals": {"title": "Периферия", "title_ro": "Periferice", "icon": "PERIPHERALS", "paths": []},
    "office": {"title": "Офисная техника", "title_ro": "Echipamente de birou", "icon": "OFFICE", "paths": []},
    "gadgets": {"title": "Гаджеты", "title_ro": "Gadgeturi", "icon": "GADGETS", "paths": []},
    "phones": {"title": "Телефоны и планшеты", "title_ro": "Telefoane și tablete", "icon": "PHONES", "paths": []},
    "tvs": {"title": "Телевизоры", "title_ro": "Televizoare", "icon": "TVS", "paths": []},
}

KNOWN_BRANDS = [
    "Lenovo", "HP", "Hewlett-Packard", "Asus", "Acer", "Dell", "Samsung", "LG",
    "MSI", "Apple", "Xiaomi", "JBL", "Sennheiser", "Huawei", "Hoco", "Kingston",
    "Apacer", "AOC", "Ezviz", "Hikvision", "TP-Link", "TP-LINK", "Mikrotik",
    "D-Link", "Ubiquiti", "Philips", "Logitech", "A4Tech", "Genius", "Canon",
    "Epson", "Transcend", "ADATA", "WD", "Seagate", "Toshiba", "Monster",
    "EPOS", "MYRIA",
]
