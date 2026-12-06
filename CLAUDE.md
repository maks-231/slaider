# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository. It's deliberately kept short — stack, commands, and rules Claude needs on every turn. The history behind these decisions (why things are built this way, bugs found and fixed, deployment war stories) lives in the `knowledge/` Obsidian vault instead — see **Knowledge base** at the bottom.

## Local dev environment

Android SDK is installed at `~/Android/Sdk` (platform-tools, `platforms;android-34`, `build-tools;34.0.0`), with `ANDROID_HOME`/`ANDROID_SDK_ROOT`/`PATH` exported from `~/.profile` (also fixes a pre-existing bug there where `JAVA_HOME` pointed at the `java` binary instead of the JDK root — this broke `sdkmanager` and would have broken any other JDK-root-expecting tool). Android Studio is installed via Flatpak (`com.google.AndroidStudio`) for IDE use; launch with `flatpak run com.google.AndroidStudio`. JDK is OpenJDK 21, already present system-wide. Primary testing target is a physical Android phone over USB — connect it with USB debugging enabled and verify with `adb devices`.

**An emulator is also available** as a fallback when the phone isn't connected: AVD `Pixel_6_API_34` (API 34, `google_apis` x86_64 image, matches the project's `compileSdk`/`targetSdk`). The `emulator` SDK package and the `system-images;android-34;google_apis;x86_64` image were installed via `sdkmanager` — **note `$ANDROID_HOME/emulator` is not on `PATH`** (only `cmdline-tools` and `platform-tools` are), so invoke it by full path: `"$ANDROID_HOME/emulator/emulator" -avd Pixel_6_API_34`. KVM acceleration works (user is in the `kvm` group, host CPU has `vmx`). The emulator reaches the backend over the same LAN IP as the phone (`SLAIDER_API_BASE_URL_DEV` in `local.properties`) without any extra network config — Android's default emulator NAT setup forwards to the host's LAN fine. A stale `Nexus_4_API_24` AVD (API 24, x86, no matching system image installed) is left over from Android Studio and doesn't load — harmless, ignore it rather than fixing it unless something actually needs API 24.

No system-wide Gradle is installed; the project's `./gradlew` wrapper is self-contained (Gradle 8.9) and should always be used instead.

`adb` needs a udev rule to see Android devices on this machine without root — `/etc/udev/rules.d/51-android.rules` (vendor id `04e8` for Samsung; add more vendor ids there if testing with a different phone brand). Without it `adb devices` silently shows nothing. Creating/editing that file needs `sudo`, which requires a real terminal (not available from inside Claude Code — no TTY for the password prompt), so ask the user to run it directly if it's ever missing.

**When driving the physical phone via `adb shell input tap` (no Claude-in-Chrome-style browser automation exists for native Android), don't estimate tap coordinates from a screenshot's visual proportions — it's unreliable and wastes several rounds of blind taps before anything registers.** Get exact bounds instead: `adb shell uiautomator dump /sdcard/ui.xml && adb pull /sdcard/ui.xml <local path>`, then grep/parse for the target `text="..."` or `content-desc="..."` and read its (or its clickable ancestor's) `bounds="[x1,y1][x2,y2]"`, tap the center. Screenshot pixel coordinates and `input tap` coordinates are both in the same physical-pixel space (confirmed via `adb shell wm size`), so the mismatch isn't a scaling bug — Compose's bottom nav bar and buttons sit noticeably lower on screen than their visual position in a downscaled screenshot preview suggests. **Two more gotchas**: a dump taken immediately after a tap can still reflect the *previous* screen if the transition/recomposition hasn't finished — add a `sleep 1-1.5` before dumping, and if bounds look wrong, re-dump rather than trusting a stale one. Also, opening the on-screen keyboard (tapping a text field) shifts a `LazyColumn`'s scroll position, which moves every bounds value below the fold — re-dump after any keyboard open/close before tapping again, don't reuse bounds from before it appeared.

## Project status

Phases 1 through 3 (offline prototype → real catalog → accounts/wishlist/real checkout) are implemented and verified end-to-end on a physical device, including everything that was originally deferred within those phases (store notification email, admin order-status panel, delivery address field, cart synced to account). The backend also has its first real public deployment (not just LAN-local), and the app has a full RU/RO language toggle (catalog content + every UI string). Phase 4 (push notifications, installment calculator, product comparison, photo reviews) has not started beyond scaffolding. Full phase-by-phase history and what shipped when: [[Дорожная карта|knowledge/Проект/Дорожная карта.md]] and `knowledge/Проект/Реализация/`.

### Open backlog (quick reference)

| Item | Status | Note |
|---|---|---|
| Push notifications | Not started | Only scaffolding (`User.fcm_token` + endpoint), no actual send wired up |
| Installment calculator | Not started | Phase 4, never discussed with client |
| Romanian language (catalog + UI) | Implemented 2026-11-30 | See `knowledge/Проект/Реализация/Локализация RU-RO.md` |
| Product comparison | Not started | Phase 4 |
| Photo reviews | Not started | Phase 4 |
| Online card payment | Declined, permanently | 2026-11-19 decision — don't raise with client or propose unprompted |
| Play Store publication | Not planned, permanently | 2026-11-29 decision — not "not yet" |
| `api.slaider.md` subdomain DNS | Won't be fixed, permanently | 2026-11-29 decision — `/app/` path-prefix workaround stays |
| Hosting/budget | Answered 2026-12-03 | Client confirmed: hosting stays on the existing `138.201.191.254` server, no separate server/budget |
| Priorities, branding | Client questions | Non-technical, independent of code, from `plans/CLIENT-MEETING-QUESTIONS.md` |
| `TermsScreen` legal review | Draft only | Not a blocker now that Play Store publication isn't happening |
| Automated tests | Implemented 2026-12-04 | Backend pytest (108 tests) + Android JUnit (100 tests) — see `knowledge/Проект/Реализация/Автотесты — детали.md` |
| Backend security hardening | Implemented 2026-12-06 | 5 findings from manual review — see `knowledge/Проект/Реализация/Безопасность backend — аудит 2026-12-06.md` |

### CS-Cart API strategy (decided against, 2026-11-18)

**User decision: do not integrate with the CS-Cart REST/GraphQL API. The app stays fully self-contained** — its own catalog sync (`backend/app/sync/`), its own accounts/wishlist/orders, its own admin panel and email notification. The API is actually reachable for reading the catalog, but `POST /api/orders/` (order creation) is confirmed broken on this CS-Cart install (`plans/CSCART-API-FINDINGS.md` — a "Simple Ultimate" mode bug forces `runtime.company_id` to `0` for admin-area requests, which `fn_place_order()` rejects) — so even reopening this wouldn't get real order creation working without a patch on the client's install. **Don't restart CS-Cart API migration work without the user explicitly reopening it.** Full rationale: `knowledge/Проект/Архитектура — скрейпинг вместо API.md`.

### Android build commands

Two product flavors (`environment` dimension, `dev`/`prod` — see **Dev/prod environment flavors** below). Gradle variant task names are flavor-qualified:

- `./gradlew assembleDevDebug` / `./gradlew assembleProdDebug` — build the debug APK for each environment (output: `app/build/outputs/apk/{dev,prod}/debug/app-{dev,prod}-debug.apk`)
- `./gradlew installDevDebug` — build and install the **dev** variant (LAN backend) on a connected device/emulator (`adb devices` must show one first)
- `./gradlew installProdDebug` — build and install the **prod** variant (real public `slaider.md` backend) — both can be installed side by side, since `dev` has an `applicationIdSuffix`
- `./gradlew lint` — Android lint (runs across both flavors by default)
- `./gradlew testDevDebugUnitTest` (or `testProdDebugUnitTest`) — local JUnit unit tests, 100 tests, repository/mapper/ViewModel logic only, no device/emulator needed

The Gradle wrapper (`./gradlew`) is committed and self-contained — no system-wide Gradle install is required. It was generated with Gradle 8.9 against AGP 8.5.2 / Kotlin 2.0.21.

### Dev/prod environment flavors

`app/build.gradle.kts` defines a `flavorDimensions("environment")` with two flavors:

- **`dev`** — `applicationIdSuffix = ".dev"` (installable side by side with `prod`), `BuildConfig.API_BASE_URL` read from `local.properties`' `SLAIDER_API_BASE_URL_DEV` key, `usesCleartextTraffic="true"` (the LAN dev backend is still plain HTTP).
- **`prod`** — no `applicationIdSuffix` (real app id, `md.slaider.app`), `BuildConfig.API_BASE_URL` = `https://slaider.md/app/` (from `local.properties`' `SLAIDER_API_BASE_URL_PROD` key) — **not** `.../app/api/`: `SlaiderApi.kt`'s endpoints already start with `api/...` (e.g. `@GET("api/categories")`), so the base URL itself must stop at `/app/` or the path doubles to `/app/api/api/categories`. `usesCleartextTraffic="false"` (real HTTPS via Let's Encrypt).

`usesCleartextTraffic` is injected via a manifest placeholder (`android:usesCleartextTraffic="${usesCleartextTraffic}"` in `AndroidManifest.xml`, set per-flavor) rather than hardcoded app-wide. Deployment details and why the prod backend lives at a path prefix instead of a subdomain: `knowledge/Проект/Реализация/Прод-деплой — детали (138.201.191.254).md`.

### Backend commands (`backend/`)

- `python3 -m venv .venv && source .venv/bin/activate && pip install -r requirements.txt` — one-time setup
- `python3 -m app.sync.run` — **current, primary way to populate `backend/catalog.db`** (SQLite, gitignored): reads directly, read-only, from the real CS-Cart MySQL database (`slaider_cscart`) and diff-syncs categories/products/prices/images into it. Needs `CSCART_DB_*` set in `.env`, pointed at a reachable CS-Cart MySQL instance — no default in `config.py`, so this will fail loudly with a connection error if `.env` is missing. Schema gotchas (price table, `id_path` prefixes, image folder) and the category-coverage/subcategory history: `knowledge/Проект/Реализация/Синхронизация каталога с CS-Cart.md`.
- `python3 -m app.scraper.run` — the old HTML scraper (polite rate-limited HTTP against slaider.md, ~4-5 minutes). Left in the repo as a fallback, no longer the normal way to populate the catalog — only reach for this if direct DB access is ever unavailable.
- `uvicorn app.main:app --host 0.0.0.0 --port 8000` — run the API server (must bind `0.0.0.0`, not `127.0.0.1`, so the phone can reach it over LAN). Order admin panel is at `/admin/orders` on the same server (password-gated via `ADMIN_PASSWORD` in `.env`) — history and UI design notes: `knowledge/Проект/Реализация/Админка заказов и email-уведомления.md`.
- Re-run `python -m app.sync.run` manually to refresh prices/stock — there's no cron/scheduler yet, this is a one-shot script
- `pip install -r requirements-dev.txt && pytest` — pytest suite, 108+ tests, isolated in-memory SQLite per test, never touches `backend/catalog.db`

### Android module layout

Single `app` module, package `md.slaider.app`:

- `data/model/` — `Category`, `Product`, `Availability`, `ProductSpec` (plain data classes, no framework deps). `Product.priceLei` and `.imageUrl` are nullable — real scraped data occasionally lacks one or the other.
- `data/remote/` — `SlaiderApi` (Retrofit interface), `dto/` (`CategoryDto`, `ProductDto`, kotlinx.serialization, snake_case `@SerialName` matching the FastAPI/Pydantic JSON)
- `data/local/catalog/` — Room `CategoryEntity`/`ProductEntity`/`CatalogDao`, the offline cache
- `data/catalog/` — `CatalogRepository` (network-backed cache: reads are Room `Flow`s, `refresh*()` suspend functions fetch from the API and upsert into Room) + `CatalogMappers.kt` (DTO ⇄ Entity ⇄ domain model mapping)
- `data/cart/` — Room `CartItemEntity`/`CartDao`/`AppDatabase` + `CartRepository` (joins cart rows with `CatalogDao`'s product cache). Synced to the account while logged in (reactive refresh/clear, explicit non-reactive merge-on-login to avoid double-counting on session restore), reverts to pure local storage for guests — see `knowledge/Проект/Реализация/Доработки аккаунта и чекаута.md` for the design and why merge specifically isn't reactive. `CartMappers.kt` holds `CartItemOutDto.toEntity()`.
- `data/order/` — `OrderRepository`: mirrors `WishlistRepository`'s shape (reacts to `AuthRepository.currentUser`, `orders: StateFlow<List<Order>>`), plus `placeOrder(...)` (mutate → refetch, returns the created order so the caller can navigate by id) and `getOrder(orderId)` (direct fetch, used by the confirmation and order-detail screens). `OrderMappers.kt` for DTO ⇄ domain. Checkout/login-gate bug history: `knowledge/Проект/Реализация/Фаза 3 — аккаунты, wishlist, чекаут.md`.
- `data/auth/` — `TokenStore` (DataStore Preferences wrapper for the JWT, unencrypted — deliberate scope decision), `AuthInterceptor` (OkHttp interceptor attaching `Authorization: Bearer <token>`), `AuthRepository` (register/login/logout/updateProfile + `currentUser: StateFlow<User?>`, restores the session on startup by calling `/api/auth/me` and clearing the token on a 401), `AuthMappers.kt`.
- `data/wishlist/` — `WishlistRepository`: **no Room, in-memory `StateFlow<List<Product>>` only** — wishlist is account data (source of truth is the backend), not anonymous device-local state like the cart. Reacts to `AuthRepository.currentUser` (refreshes on login, clears on logout); mutations call the backend then refetch. `WishlistMappers.kt` holds a direct `ProductDto.toDomain()` (no entity step, unlike catalog).
- `data/settings/` — `AppLanguage` enum + `LanguageStore` (DataStore-backed RU/RO toggle, independent of login state) + `LanguageInterceptor` (adds `Accept-Language: ru|ro` to every request). Design and gotchas: `knowledge/Проект/Реализация/Локализация RU-RO.md`.
- `di/AppModule.kt` — Room database/DAO bindings + the auth `DataStore<Preferences>` binding; `di/NetworkModule.kt` — Retrofit/OkHttp/Json bindings, including `AuthInterceptor`/`LanguageInterceptor` on the shared `OkHttpClient`
- `ui/theme/` — Compose theme (blue accent, light-only — no dark theme was designed yet)
- `ui/strings/` — `Localization.kt` (`LocalAppLanguage` composition local + `@Composable fun loc(ru, ro)`, the in-house translation layer — no Android string resources are used anywhere in `ui/`) + `AppLanguageViewModel.kt` + the shared `UiError` enum for ViewModel-originated error messages that need to react to the language toggle. Full design, including why `loc()` can't be called from a non-Composable context: `knowledge/Проект/Реализация/Локализация RU-RO.md`.
- `ui/nav/` — `Destinations`, `SlaiderNavHost` (provides `LocalAppLanguage` at the root), `SlaiderBottomNavBar` (3 tabs: Каталог/Корзина/Аккаунт; `LOGIN`/`REGISTER`/`WISHLIST`/`TERMS` are full-screen routes, not bottom-bar tabs). `BottomNavViewModel` feeds a cart-count `Badge` on the Корзина tab.
- `ui/common/` — shared composables (`ProductGridCard`, `ProductImage` — network image with a placeholder for 404s/missing photos, `AvailabilityBadge`, `SlaiderSearchField`, price formatting incl. `formatLeiOrAsk` for null prices, category→icon mapping)
- `ui/catalog/`, `ui/productlist/`, `ui/productdetail/`, `ui/cart/`, `ui/checkout/`, `ui/orderconfirmed/`, `ui/account/`, `ui/auth/`, `ui/wishlist/`, `ui/orderhistory/`, `ui/legal/` — one package per screen, each with a `*Screen.kt` (Compose) + `*ViewModel.kt` (`@HiltViewModel`) pair. `ui/checkout/CheckoutOptions.kt`'s `DeliveryOption`/`PaymentOption.title` are sent verbatim to the backend as `Order.delivery_label`/`payment_label` — **must stay Russian regardless of UI language** (the admin panel and order emails are RU-only); use the separate `displayTitle()`/`displayDescription()` extensions for on-screen rendering instead of translating the enum's own `title` (regression-tested, see `knowledge/Проект/Реализация/Локализация RU-RO.md`). `ui/legal/TermsScreen.kt` is a static, non-ViewModel screen with draft (not real legal advice, explicitly flagged in-app) terms-of-use/privacy-policy copy in both languages — why it exists and its scope: `knowledge/Проект/Реализация/Доработки аккаунта и чекаута.md`.

### Backend layout (`backend/app/`)

- `config.py` — `CATEGORY_MAP`: the 13 app categories' titles (RU + hand-curated RO)/icons (real CS-Cart category membership lives in `sync/category_map.py`), known-brand list for brand-guessing. Loads `.env` and exposes every environment-specific setting — every credential/host/port (`JWT_SECRET_KEY`, `CSCART_DB_*`, `CSCART_PUBLIC_BASE_URL`, `SMTP_*`, `STORE_NOTIFICATION_EMAIL`, `ADMIN_PASSWORD`) has no hardcoded fallback, `.env`-only by deliberate choice.
- `models.py` / `db.py` — SQLAlchemy ORM models, SQLite session setup (`backend/catalog.db`). `Product`/`Category` hold **no text fields at all** — `title`/`description`/`subcategory` (products) and `title` (categories) live exclusively in `ProductTranslation`/`CategoryTranslation` (composite PK `(product_id|category_id, lang_code)`), one row per language **including `"ru"`** — same shape CS-Cart itself uses (`cscart_products` + `cscart_product_descriptions`). `WishlistItem`/`CartItem` have composite PKs (`user_id`, `product_id`) — naturally idempotent add/remove. `Order` is the one app-owned entity with a plain autoincrement `Integer` PK (human-facing "Заявка №N"). `OrderItem` snapshots `title`/`price_lei` at order time (always the `"ru"` translation, since the admin panel/emails are RU-only) instead of just FK-ing `Product`, plus a live (non-snapshotted) `product` relationship used only to read `Product.image_url` for order emails. `Product.is_active`/`User.is_active` are soft-delete flags (never hard-deleted — `WishlistItem`/`OrderItem` reference by id, deactivation/monitoring design: `knowledge/Проект/Реализация/Доработки аккаунта и чекаута.md`). `User.phone` is `unique=True`. Most tables have `created_at`/`updated_at`. Translation-table design rationale and the schema migration that moved `"ru"` into it too: `knowledge/Проект/Реализация/Локализация RU-RO.md`.
- `security.py` — password hashing (`bcrypt`) and JWT issuing/decoding (`PyJWT`), plus the `get_current_user` FastAPI dependency used to protect routes (also rejects a deactivated `is_active=False` user even with an otherwise-valid token).
- `rate_limit.py` — in-memory per-process sliding-window login rate limiter (`rate_limit(key_prefix, max_attempts, window_seconds)`), applied to `/api/auth/login` and `/admin/login`. Why not nginx `limit_req`/`slowapi`, and the `X-Forwarded-For` caveat for prod: `knowledge/Проект/Реализация/Безопасность backend — аудит 2026-12-06.md`.
- `localization.py` — `get_lang()` (FastAPI dependency reading `Accept-Language`, defaults to `"ru"`) plus `localize_products()`/`localize_categories()`, batch-fetching translations and building `ProductOut`/`CategoryOut` explicitly; `get_product_title(product_id, lang, db)` for single-value lookups. Design: `knowledge/Проект/Реализация/Локализация RU-RO.md`.
- `notifications.py` — shared `_send_email(subject, to, plain_text, html, log_ref, images=None)` helper used by `send_order_notification` (store, on order creation), `send_order_received_email` (customer, on order creation), `send_order_status_update_email` (customer, on an admin status change), `send_welcome_email` (customer, on registration). Order-creation emails run via `BackgroundTasks`, not inline in the request — why that needs its own DB session, not just the ORM object: `knowledge/Проект/Реализация/Безопасность backend — аудит 2026-12-06.md`. Never raises into the request path — a missing/invalid SMTP config or a send failure just logs and swallows. Gmail app-password/inline-image gotchas: `knowledge/Проект/Реализация/Админка заказов и email-уведомления.md`.
- `admin.py` — `/admin/*` routes: a small server-rendered HTML panel (no Jinja2, no JS framework — plain f-string HTML + inline vanilla JS, AJAX partial-DOM-swap for search/sort/pagination) with shared top navigation between `/admin/orders` (view/search/sort orders, change `Order.status`) and `/admin/users` (search/sort/paginate users, activate/deactivate — flips `User.is_active`, immediately revoking the user's token). Single shared password (`ADMIN_PASSWORD`), compared with `secrets.compare_digest` and rate-limited (see `rate_limit.py` above); session cookie reuses `security.py`'s JWT helpers with a fixed `"admin"` subject, `secure` flag set from the request scheme. UI design rationale (AJAX partial swap, `form=` attribute trick): `knowledge/Проект/Реализация/Админка заказов и email-уведомления.md`.
- `sync/` — current catalog source: `cscart_db.py` (second, read-only SQLAlchemy engine pointed at `slaider_cscart`), `category_map.py` (real CS-Cart `category_id` sets per app category), `queries.py` (raw SQL), `run.py` (entrypoint, `python -m app.sync.run`; diff-aware upsert + soft-delete, unconditional per-run merge for translation rows). Schema gotchas and category-coverage history: `knowledge/Проект/Реализация/Синхронизация каталога с CS-Cart.md`.
- `scraper/` — the old HTML scraper. Left in the repo unused as a fallback; superseded by `sync/`.
- `schemas.py` / `main.py` — Pydantic response models + FastAPI routes: catalog (`/api/categories`, `/api/categories/{id}/products`, `/api/products/{id}`, `/api/products/{id}/related`, `/api/search`, all `lang`-aware via `Depends(get_lang)`), auth (`/api/auth/register`, `/api/auth/login`, `GET`/`PUT`/`DELETE /api/auth/me`), wishlist (`GET`/`POST`/`DELETE /api/wishlist[/{product_id}]`), cart (`GET`/`DELETE /api/cart`, `PUT /api/cart/{product_id}` — sync-with-account design: `knowledge/Проект/Реализация/Доработки аккаунта и чекаута.md`), orders (`POST`/`GET /api/orders`, `GET /api/orders/{id}` — `POST` snapshots price/title server-side, 400 on an empty/duplicated-`product_id` item list, 404 on an unknown product or someone else's order). `RegisterRequest`/`OrderItemCreate` are field-validated (email format, password length, phone pattern, quantity bounds — see `knowledge/Проект/Реализация/Безопасность backend — аудит 2026-12-06.md`). All order/wishlist/cart/auth routes protected by `get_current_user`. `main.py` calls `Base.metadata.create_all(bind=engine)` on startup.

## What this project is

An Android app for **slaider.md**, an IT/electronics retailer in Moldova (CS-Cart-based online store). The full product vision (in `plans/PROPOSAL.md`) lets users create an account, browse the catalog, and complete real purchases — but that full scope ships in stages, not all at once. See **Delivery phasing** below before writing any code.

Full analysis of the source website and the proposed architecture, tech stack, screen list, and sequencing live in `plans/PROPOSAL.md` — read it before starting any implementation work. Key points from that document:

- **Source site runs on CS-Cart. The integration path is a direct read-only sync against the CS-Cart MySQL database, not the official REST API** (see **CS-Cart API strategy** above). Because the app doesn't use CS-Cart accounts/orders, the app's user accounts, cart, and orders are its own — accounts/carts/orders live in the backend's own database, and checkout produces an order *request* (notified to the store via email) rather than a real CS-Cart order.
- **Site supports RU/RO languages and MDL/USD currencies.** The app shipped Russian-only at MVP, then gained a full RU/RO toggle 2026-11-30 (catalog content + every static UI string — see `knowledge/Проект/Реализация/Локализация RU-RO.md`). Currency switching (MDL/USD) is not implemented.
- **No online card payment (confirmed, permanent decision — 2026-11-19).** Payment happens only in person, at the moment of delivery or pickup — cash or card via a physical terminal (`PaymentOption.CASH`/`CARD`). No online acquiring integration of any kind (e.g. maib ecommerce) is planned. Don't propose or scope this without the user raising it first.
- **Delivery options**: in-store pickup, Bălți/Chișinău delivery, SlaideR courier (northern Moldova), Nova Poshta nationwide.
- **No installment/credit calculator** — Microinvest/Iute Credit/Easy Credit integration deferred to Phase 4, never discussed with the client yet.
- **Android only, no iOS planned** — plain Kotlin/Jetpack Compose, no Kotlin Multiplatform.
- **No existing brand kit** — the app's visual design is derived from the current site's style (blue accent, minimal look).

## Delivery phasing — read before writing code

Full roadmap: `plans/ROADMAP.md` and `knowledge/Проект/Дорожная карта.md`. Four phases, each adding one major capability — **all four are at least started**, so this is now mostly a reference for what belongs where rather than a gate on current work:

- **Phase 1**: fully offline app, zero backend/network calls, hardcoded sample data, local-only cart, mocked checkout. Done — decisions: `knowledge/Проект/Реализация/Фазы 1-2 — заметки реализации.md`.
- **Phase 2**: backend proxy serves the real catalog as read-only JSON; Android switches from hardcoded data to it. Still no accounts, cart still local-only, checkout still mocked. Done — same note as Phase 1 above.
- **Phase 3**: real registration/login (the app's own accounts, not CS-Cart logins), personal account, wishlist, cart/wishlist synced to the account, real checkout that creates an order and notifies the store. Done, including everything originally deferred within it (store email, admin status panel, delivery address, cart sync) — `knowledge/Проект/Реализация/Фаза 3 — аккаунты, wishlist, чекаут.md` and `.../Доработки аккаунта и чекаута.md`.
- **Phase 4**: push notifications (not started beyond scaffolding), installment calculator (not started), Romanian language (done), product comparison (not started), photo reviews (not started). Online card payment is explicitly not part of this.

The Figma prototype (`plans/PROPOSAL.md` §4, screenshots in `prototypes/`) shows the full product vision — that documents where the product was headed, not a sign those screens belonged in the Phase 1 build.

## Stack

- **Backend**: Python + FastAPI + SQLite. Catalog sync via `backend/app/sync/` (direct read-only CS-Cart MySQL access); `backend/app/scraper/` (HTML scraping) is an unused fallback.
- **Android**: Kotlin, Jetpack Compose + Material 3, MVVM/Clean Architecture, Retrofit + OkHttp + kotlinx.serialization, Room (cart + offline catalog cache), Hilt (DI), Coroutines/Flow, Coil (images).

See `plans/PROPOSAL.md` §2–4 for full rationale and the proposed screen list, and `plans/ROADMAP.md` for what ships when.

## Knowledge base

`knowledge/` is an Obsidian vault with notes on the company (`Компания/`) and the project (`Проект/`), cross-linked via `[[wiki-links]]`. Start at `knowledge/Home.md`.

**`knowledge/Проект/Реализация/`** holds the decision/bug-fix history that used to live in this file as dated "implementation notes" sections — one note per theme, also linked inline above wherever this file mentions the relevant file/feature:

- `Фазы 1-2 — заметки реализации.md` — Phase 1 scaffolding, Phase 2 scraper-era decisions
- `Фаза 3 — аккаунты, wishlist, чекаут.md` — accounts/wishlist/checkout build, the `replay=0` login-redirect bug
- `Админка заказов и email-уведомления.md` — `/admin/*`, SMTP, order lifecycle emails
- `Синхронизация каталога с CS-Cart.md` — `sync/` build, full-catalog coverage, subcategory filter
- `Доработки аккаунта и чекаута.md` — delivery address, soft-delete, registration hardening, Terms screen, cart↔account sync
- `Прод-деплой — детали (138.201.191.254).md` — Python rebuild, nginx/VestaCP, DNS saga
- `Локализация RU-RO.md` — translation-table design, UI string layer, the schema migration
- `Автотесты — детали.md` — backend/Android test setup and dispatcher gotchas
- `Безопасность backend — аудит 2026-12-06.md` — the 2026-12-06 hardening pass

When something in this file's "current state" sections changes (a model's shape, an endpoint, a build flavor), update this file; when the *why* behind a decision or the story of a bug matters, write or update a note in `Реализация/` instead of growing this file again.

## Session logs

`logs/` holds dated, chronological session logs (e.g. `logs/2026-11-03-session.md`) recording what was actually done in each work session — not a substitute for `plans/PROPOSAL.md` or `knowledge/`, which hold current-state facts and decisions. When starting a new substantial work session, add a new dated log file rather than appending indefinitely to an old one.
