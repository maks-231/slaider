# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Local dev environment

Android SDK is installed at `~/Android/Sdk` (platform-tools, `platforms;android-34`, `build-tools;34.0.0`), with `ANDROID_HOME`/`ANDROID_SDK_ROOT`/`PATH` exported from `~/.profile` (also fixes a pre-existing bug there where `JAVA_HOME` pointed at the `java` binary instead of the JDK root — this broke `sdkmanager` and would have broken any other JDK-root-expecting tool). Android Studio is installed via Flatpak (`com.google.AndroidStudio`) for IDE use; launch with `flatpak run com.google.AndroidStudio`. JDK is OpenJDK 21, already present system-wide. Testing target is a physical Android phone over USB (not an emulator) — connect it with USB debugging enabled and verify with `adb devices`.

No system-wide Gradle is installed; the project's `./gradlew` wrapper is self-contained (Gradle 8.9) and should always be used instead.

`adb` needs a udev rule to see Android devices on this machine without root — `/etc/udev/rules.d/51-android.rules` (vendor id `04e8` for Samsung; add more vendor ids there if testing with a different phone brand). Without it `adb devices` silently shows nothing. Creating/editing that file needs `sudo`, which requires a real terminal (not available from inside Claude Code — no TTY for the password prompt), so ask the user to run it directly if it's ever missing.

## Project status

Phase 2 is implemented and verified end-to-end on a physical device: the backend proxy (`backend/`, Python/FastAPI/SQLite) scrapes the real slaider.md catalog, and the Android app (`app/`) consumes it over Retrofit with a Room offline cache, replacing Phase 1's hardcoded data entirely.

### Android build commands

- `./gradlew assembleDebug` — build the debug APK (output: `app/build/outputs/apk/debug/app-debug.apk`)
- `./gradlew installDebug` — build and install on a connected device/emulator (`adb devices` must show one first)
- `./gradlew lint` — Android lint
- No unit/instrumented tests exist yet (business logic is still thin enough that manual testing covers it)

The Gradle wrapper (`./gradlew`) is committed and self-contained — no system-wide Gradle install is required. It was generated with Gradle 8.9 against AGP 8.5.2 / Kotlin 2.0.21.

**Backend base URL is machine-specific right now** (Phase 2 backend is local-only, no deployment — see Phase 2 notes below). It's read from `local.properties` (gitignored) via the `SLAIDER_API_BASE_URL` key, e.g. `SLAIDER_API_BASE_URL=http://192.168.100.8:8000/`, and injected as `BuildConfig.API_BASE_URL`. If that file or key is missing, the build falls back to a hardcoded LAN IP that's very likely stale on a different machine/network — set it explicitly rather than trusting the fallback.

### Backend commands (`backend/`)

- `python3 -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt` — one-time setup
- `python3 -m app.scraper.run` — run the full catalog scrape (polite rate-limited HTTP against slaider.md, ~4-5 minutes), populates `backend/catalog.db` (SQLite, gitignored)
- `uvicorn app.main:app --host 0.0.0.0 --port 8000` — run the API server (must bind `0.0.0.0`, not `127.0.0.1`, so the phone can reach it over LAN)
- Re-run the scraper manually to refresh prices/stock — there's no cron/scheduler yet, this is a one-shot script

### Android module layout

Single `app` module, package `md.slaider.app`:

- `data/model/` — `Category`, `Product`, `Availability`, `ProductSpec` (plain data classes, no framework deps). `Product.priceLei` and `.imageUrl` are nullable — real scraped data occasionally lacks one or the other.
- `data/remote/` — `SlaiderApi` (Retrofit interface), `dto/` (`CategoryDto`, `ProductDto`, kotlinx.serialization, snake_case `@SerialName` matching the FastAPI/Pydantic JSON)
- `data/local/catalog/` — Room `CategoryEntity`/`ProductEntity`/`CatalogDao`, the offline cache
- `data/catalog/` — `CatalogRepository` (network-backed cache: reads are Room `Flow`s, `refresh*()` suspend functions fetch from the API and upsert into Room) + `CatalogMappers.kt` (DTO ⇄ Entity ⇄ domain model mapping)
- `data/cart/` — Room `CartItemEntity`/`CartDao`/`AppDatabase` + `CartRepository` (joins cart rows with `CatalogDao`'s product cache — the catalog itself lives in the `CatalogDao` tables now, not hardcoded)
- `data/order/` — `OrderSummary` + `LastOrderHolder`, an in-memory singleton holding the most recent mock order for the confirmation screen (still no real order history)
- `di/AppModule.kt` — Room database/DAO bindings; `di/NetworkModule.kt` — Retrofit/OkHttp/Json bindings
- `ui/theme/` — Compose theme (blue accent, light-only — no dark theme was designed yet)
- `ui/nav/` — `Destinations`, `SlaiderNavHost`, `SlaiderBottomNavBar` (3 tabs: Каталог/Корзина/Аккаунт)
- `ui/common/` — shared composables (`ProductGridCard`, `ProductImage` — network image with a placeholder for 404s/missing photos, `AvailabilityBadge`, `SlaiderSearchField`, price formatting incl. `formatLeiOrAsk` for null prices, category→icon mapping)
- `ui/catalog/`, `ui/productlist/`, `ui/productdetail/`, `ui/cart/`, `ui/checkout/`, `ui/orderconfirmed/`, `ui/account/` — one package per screen, each with a `*Screen.kt` (Compose) + `*ViewModel.kt` (`@HiltViewModel`) pair. The catalog-facing ViewModels now hold `StateFlow`s sourced from `CatalogRepository` instead of plain vals over static data.

### Backend layout (`backend/app/`)

- `config.py` — `CATEGORY_MAP`: the 6 app categories mapped to real slaider.md category paths (see Phase 2 notes), scrape politeness/limits, known-brand list for brand-guessing
- `models.py` / `db.py` — SQLAlchemy `Category`/`Product` ORM models, SQLite session setup (`backend/catalog.db`)
- `scraper/http.py` — rate-limited `httpx` + BeautifulSoup fetch helper
- `scraper/categories.py` — category page pagination → product detail URLs
- `scraper/product_detail.py` — product page → title/price/stock/sku/description/image/brand
- `scraper/run.py` — orchestrates the full scrape, entrypoint `python -m app.scraper.run`
- `schemas.py` / `main.py` — Pydantic response models + FastAPI routes (`/api/categories`, `/api/categories/{id}/products`, `/api/products/{id}`, `/api/products/{id}/related`, `/api/search`)

### Phase 1 implementation notes (decisions made during scaffolding)

- **Bottom nav is 3 tabs** (Каталог / Корзина / Аккаунт), not the 4 shown in the Figma prototype (which also had "Поиск") — search lives in the Catalog screen's search field instead, and the Аккаунт tab is a static placeholder explaining accounts arrive in a later phase. User-confirmed decision.
- **Package name**: `md.slaider.app` (user-confirmed).
- `minSdk` 26 / `targetSdk` & `compileSdk` 34.
- No app icon density set was produced (adaptive icon XML only) — matches the ROADMAP's explicit note that publication-grade assets aren't needed until a real release is decided.

### Phase 2 implementation notes (decisions made while building the backend)

- **Backend stack**: Python + FastAPI + SQLite (user-confirmed over Node.js/TypeScript and over PostgreSQL) — SQLite is a single gitignored file (`backend/catalog.db`), no DB server to run; revisit for PostgreSQL once Phase 3 adds accounts/carts/orders server-side.
- **Scraping approach**: plain HTTP + HTML parsing (`httpx` + BeautifulSoup/lxml), no headless browser needed. Category/listing pages on slaider.md render product **names and links** statically but load **prices via client-side AJAX** (CS-Cart's `cm-reload-*` mechanism) — empty in raw HTML. Individual **product detail pages** do render price, stock, SKU, and `og:image` statically, so the scraper always visits each product's own page rather than trying to scrape listings directly.
- **Category mapping is a deliberate scope decision, not the full site**: the real slaider.md taxonomy is far deeper/messier than the app's 6 categories (hundreds of nested subcategories). `backend/app/config.py`'s `CATEGORY_MAP` maps each app category to a handful of real category paths found by manual inspection (e.g. `laptops` → the 8 brand subcategories under `/noutbuki/`; `desktops` → `/kompyutery-i-komplektuyuschie/`). This is a representative slice (431 real products scraped as of the first run), not a mirror of the entire catalog. Extending coverage later just means adding more paths to that map.
- **Real-world data is messy and the app handles it gracefully, not by hiding it**: some products have brand-mismatched categorization (e.g. a few non-HP laptops show up under an HP-heavy page — that's the live site's own categorization, not a scraper bug), some have no price (`Product.priceLei: Int?`, UI shows "Цена по запросу"), and some have an `og:image` URL that 404s on the real site (products without an uploaded photo still get a predictable-but-nonexistent image path from the site's template) — `ui/common/ProductImage.kt` shows a neutral placeholder icon for those instead of a broken image.
- **No spec/characteristics table**: the real site doesn't expose a clean characteristics table for most products the way the Figma mockup implied — `Product.specs` stays an empty list from the backend today, and `ProductDetailScreen` hides the "Характеристики" section entirely when it's empty rather than showing a blank one.
- **Hosting**: local-only on the dev machine for now (user-confirmed) — the phone reaches it over LAN Wi-Fi (both on `192.168.100.x`), not a public deployment. This is why `android:usesCleartextTraffic="true"` is set app-wide in the manifest (no HTTPS yet) — revisit once/if the backend gets real hosting.
- **Known minor regression**: the catalog category grid now sorts alphabetically by title (`ORDER BY title` in `CatalogDao`) instead of Phase 1's hand-picked order (Ноутбуки first, etc.), since categories come from the API/Room rather than a fixed list. Cosmetic, not fixed yet — flagged for whoever picks this up next.
- **Cart survives a catalog refresh**: `CartRepository` joins cart rows against `CatalogDao`'s live product cache (not a snapshot), so prices/availability shown in the cart stay current with whatever's cached — by design, matches how a real store would behave.

## What this project is

An Android app for **slaider.md**, an IT/electronics retailer in Moldova (CS-Cart-based online store). The full product vision (in `plans/PROPOSAL.md`) lets users create an account, browse the catalog, and complete real purchases — but that full scope ships in stages, not all at once. See **Delivery phasing** below before writing any code.

Full analysis of the source website and the proposed architecture, tech stack, screen list, and sequencing live in `plans/PROPOSAL.md` — read it before starting any implementation work. Key points from that document:

- **Source site runs on CS-Cart. No CS-Cart admin/API access is available (confirmed) — the integration path is HTML scraping, not the official REST API.** Normal catalog/product pages are public and unauthenticated (no key needed to browse them in a browser), so scraping them is viable. A backend proxy is required: it scrapes/caches the catalog and exposes its own JSON API to the Android app. Because there's no real CS-Cart API access, the app's user accounts, cart, and "orders" are **not** real CS-Cart accounts/orders — accounts/carts live in the proxy's own database, and checkout produces an order *request* (e.g. notified to the store via email/Telegram) rather than a real CS-Cart order created through an API.
- **Site supports RU/RO languages and MDL/USD currencies**, but the app's MVP ships **Russian-only** (confirmed decision) — no in-app language switcher until a later phase; currency switching (MDL/USD) is still in scope for MVP.
- **No online card payment in MVP (confirmed decision).** The live site only shows in-person card payment at the Bălți branch. The app's MVP supports only "cash on delivery" and "bank transfer" (as an order request, no acquiring integration). Real online card acquiring (e.g. maib ecommerce) is an explicit stage-2 candidate, not part of MVP.
- **Delivery options to support**: in-store pickup, Bălți/Chișinău delivery, SlaideR courier (northern Moldova), Nova Poshta nationwide.
- **No installment/credit calculator in MVP (confirmed decision)** — Microinvest/Iute Credit/Easy Credit integration deferred to stage 2.
- **Android only, no iOS planned (confirmed decision)** — write plain Kotlin/Jetpack Compose; no need to hedge toward Kotlin Multiplatform.
- **No existing brand kit (confirmed decision)** — the app's visual design is derived from the current site's style (blue accent, minimal look), not a pre-existing brand guide.

## Delivery phasing — read before writing code

Full roadmap: `plans/ROADMAP.md`. **Current priority is Phase 1**, which is deliberately scoped down from the full `plans/PROPOSAL.md` vision. Four phases, each adding one major capability:

- **Phase 1 (current)**: fully offline app, **zero backend/network calls of any kind**. Catalog + product detail run on **hardcoded sample data built into the app** (reuse the same sample products as the Figma prototype: Apacer RAM, Lenovo/HP/Asus laptops, SSD, JBL headphones, Ezviz camera, AOC monitor — including their already-generated images as local app resources). No login/registration screen (guest-only). Cart is fully functional but **local-only** (Room). No wishlist. Checkout UI is complete (delivery/payment selection, summary) but submitting it is a **mock operation** — no network call, just a locally-generated fake order number and a "Заявка принята" success screen. No order history, no personal account. Purpose: an installable APK for internal/manual testing — not a Play Store release, so publication requirements (adaptive icon densities, Data Safety form, store review) don't apply yet. No fixed deadline — paced by readiness, not a date.
- **Phase 2 (done)**: backend proxy scrapes/caches the real catalog from slaider.md and serves it as read-only JSON. Android switches catalog/product-detail from hardcoded data to this real API (Retrofit + Room cache). Everything else is unchanged: still no accounts, cart still local-only, checkout still mocked (now with real product data in the fake order), still no wishlist. See **Phase 2 implementation notes** above for what was actually scraped and the tradeoffs made.
- **Phase 3**: adds real registration/login (the app's own accounts, not CS-Cart logins — see above), personal account, wishlist (introduced here, not Phase 1), cart/wishlist synced to the account, and a *real* checkout that creates an order request on the backend proxy and notifies the store (email/Telegram). Order history becomes real at this point.
- **Phase 4**: push notifications, installment calculator, Romanian language, product comparison, photo reviews, and — only if separately decided — real online card payment.

**Practical consequence**: Phase 1 has no backend at all — don't build the scraper or any API client in Phase 1. The backend proxy only appears in Phase 2, and even then it's read-only (no auth, no user/cart/order tables) until Phase 3.

The Figma prototype (`plans/PROPOSAL.md` §4, screenshots in `prototypes/`) shows the *full* product vision including login/account/order-history/wishlist screens — that's intentional (it documents where the product is headed), not a sign those screens belong in the Phase 1 app build.

## Stack (fixed as of Phase 2)

- **Backend proxy**: Python + FastAPI + SQLite, scraper via `httpx` + BeautifulSoup/lxml (see Phase 2 notes above). Gains user accounts/carts/order-requests in Phase 3 — likely when PostgreSQL gets reconsidered.
- **Android**: Kotlin, Jetpack Compose + Material 3, MVVM/Clean Architecture, Retrofit + OkHttp + kotlinx.serialization, Room (cart + offline catalog cache), Hilt (DI), Coroutines/Flow, Coil (images).

See `plans/PROPOSAL.md` §2–4 for full rationale and the proposed screen list, and `plans/ROADMAP.md` for what ships when.

## Knowledge base

`knowledge/` is an Obsidian vault with notes on the company (`Компания/`) and the project (`Проект/`), cross-linked via `[[wiki-links]]`. Start at `knowledge/Home.md`. It duplicates some of what's in `plans/PROPOSAL.md` and this file but in a more granular, linkable form — prefer updating both when a documented fact changes (e.g. a resolved open question, a new architecture decision) so they don't drift apart.

## Session logs

`logs/` holds dated, chronological session logs (e.g. `logs/2026-11-03-session.md`) recording what was actually done in each work session — not a substitute for `plans/PROPOSAL.md` or `knowledge/`, which hold current-state facts and decisions. When starting a new substantial work session, add a new dated log file rather than appending indefinitely to an old one.
