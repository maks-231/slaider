"""Scraper and app configuration.

Category mapping is a deliberate scope decision for Phase 2: the Android app's
6 hardcoded categories from Phase 1 (see app/data/sample/SampleCatalog.kt) are
mapped to the closest real slaider.md category paths, found by manually
inspecting the live site's navigation. The real site's taxonomy is much
deeper/messier than these 6 buckets (hundreds of nested subcategories), so
this is a representative slice, not the full site.
"""

import os

from dotenv import load_dotenv

load_dotenv()

# Dev fallback so the server still boots without a .env file; real deployments
# must set a proper secret via the environment.
JWT_SECRET_KEY = os.getenv("JWT_SECRET_KEY", "insecure-dev-secret-change-me")
JWT_ALGORITHM = "HS256"
JWT_EXPIRE_MINUTES = 60 * 24 * 30  # 30 days — no refresh token flow yet (Phase 3a scope)

BASE_URL = "https://slaider.md"
USER_AGENT = "Mozilla/5.0 (compatible; SlaiderAppScraper/0.1; +https://slaider.md)"

# Be a polite scraper: robots.txt doesn't disallow catalog pages, but we still
# throttle requests rather than hammering the site.
REQUEST_DELAY_SECONDS = 0.4
REQUEST_TIMEOUT_SECONDS = 15.0

# Direct read-only connection to the real CS-Cart MySQL database (replaces the
# HTML scraper — see app/sync/). Defaults point at the local Docker test copy
# (cscart-local) so `python -m app.sync.run` works out of the box on this dev
# machine without a .env file. Real production credentials (if ever granted
# by the client) go in .env, never hardcoded here.
CSCART_DB_HOST = os.getenv("CSCART_DB_HOST", "127.0.0.1")
CSCART_DB_PORT = int(os.getenv("CSCART_DB_PORT", "33061"))
CSCART_DB_USER = os.getenv("CSCART_DB_USER", "slaider_cscart")
CSCART_DB_PASSWORD = os.getenv("CSCART_DB_PASSWORD", "localdevpw")
CSCART_DB_NAME = os.getenv("CSCART_DB_NAME", "slaider_cscart")

# Base URL used to build product image links from the image_path stored in
# cscart_images (e.g. "0000017847.jpeg" -> "{base}/images/detailed/1/0000017847.jpeg").
# Defaults to the local test copy's web server; set to the real domain once
# pointed at production.
CSCART_PUBLIC_BASE_URL = os.getenv("CSCART_PUBLIC_BASE_URL", "http://localhost")

# Safety net so a single huge real category (e.g. "компьютеры и
# комплектующие" has 200+ products across all its sub-parts) can't make a
# scrape run unbounded. Generous enough to give the app a real, varied
# catalog without a multi-thousand-product crawl.
MAX_PRODUCTS_PER_SEED_PATH = 100

# app category id -> (title, icon, [real site category paths to crawl])
# icon values match md.slaider.app.data.model.CategoryIcon on the Android side.
CATEGORY_MAP: dict[str, dict] = {
    "laptops": {
        "title": "Ноутбуки",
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
        "icon": "NETWORKING",
        "paths": ["setevoe-oborudovanie"],
    },
    "appliances": {
        "title": "Бытовая техника",
        "icon": "APPLIANCES",
        "paths": ["mda-krupnobytovaya-tehnika", "sda-melkobytovaya-tehnika"],
    },
    "surveillance": {
        "title": "Видеонаблюдение",
        "icon": "SURVEILLANCE",
        "paths": ["novinki/ezviz-kamery-dlya-doma"],
    },
    "audio": {
        "title": "Аудиотехника",
        "icon": "AUDIO",
        "paths": [
            "audio-tehnika-gadzhety/naushniki",
            "audio-tehnika-gadzhety/naushniki/bluetooth",
            "audio-tehnika-gadzhety/kolonki",
        ],
    },
}

KNOWN_BRANDS = [
    "Lenovo", "HP", "Hewlett-Packard", "Asus", "Acer", "Dell", "Samsung", "LG",
    "MSI", "Apple", "Xiaomi", "JBL", "Sennheiser", "Huawei", "Hoco", "Kingston",
    "Apacer", "AOC", "Ezviz", "Hikvision", "TP-Link", "TP-LINK", "Mikrotik",
    "D-Link", "Ubiquiti", "Philips", "Logitech", "A4Tech", "Genius", "Canon",
    "Epson", "Transcend", "ADATA", "WD", "Seagate", "Toshiba", "Monster",
    "EPOS", "MYRIA",
]
