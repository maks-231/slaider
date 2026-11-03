# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Local dev environment

Android SDK is installed at `~/Android/Sdk` (platform-tools, `platforms;android-34`, `build-tools;34.0.0`), with `ANDROID_HOME`/`ANDROID_SDK_ROOT`/`PATH` exported from `~/.profile` (also fixes a pre-existing bug there where `JAVA_HOME` pointed at the `java` binary instead of the JDK root — this broke `sdkmanager` and would have broken any other JDK-root-expecting tool). Android Studio is installed via Flatpak (`com.google.AndroidStudio`) for IDE use; launch with `flatpak run com.google.AndroidStudio`. JDK is OpenJDK 21, already present system-wide. Testing target is a physical Android phone over USB (not an emulator) — connect it with USB debugging enabled and verify with `adb devices`.

## Project status

This repository is **pre-implementation**. No Android project (no Gradle files, no source code) has been scaffolded yet. The only content is a planning document at `plans/PROPOSAL.md`. There are currently no build, lint, or test commands because there is no buildable project.

When code is eventually scaffolded here, update this file with the real build/lint/test commands (e.g. `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, `./gradlew lint`) and module layout — do not invent them in the meantime.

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
- **Phase 2**: introduces the backend proxy for the first time — scrapes/caches the real catalog from slaider.md and serves it as read-only JSON (see architecture note below). Android switches catalog/product-detail from hardcoded data to this real API (Retrofit + Room cache). Everything else is unchanged: still no accounts, cart still local-only, checkout still mocked (now with real product data in the fake order) , still no wishlist.
- **Phase 3**: adds real registration/login (the app's own accounts, not CS-Cart logins — see above), personal account, wishlist (introduced here, not Phase 1), cart/wishlist synced to the account, and a *real* checkout that creates an order request on the backend proxy and notifies the store (email/Telegram). Order history becomes real at this point.
- **Phase 4**: push notifications, installment calculator, Romanian language, product comparison, photo reviews, and — only if separately decided — real online card payment.

**Practical consequence**: Phase 1 has no backend at all — don't build the scraper or any API client in Phase 1. The backend proxy only appears in Phase 2, and even then it's read-only (no auth, no user/cart/order tables) until Phase 3.

The Figma prototype (`plans/PROPOSAL.md` §4, screenshots in `prototypes/`) shows the *full* product vision including login/account/order-history/wishlist screens — that's intentional (it documents where the product is headed), not a sign those screens belong in the Phase 1 app build.

## Recommended stack (proposed, not yet committed)

- **Backend proxy** (required starting Phase 2, not Phase 1 — see **Delivery phasing** above): scrapes/caches the site's catalog, serves it as JSON; gains user accounts/carts/order-requests in Phase 3. Stack not yet fixed — proposal suggests Node.js/TypeScript or Python + an HTML scraper (Cheerio/BeautifulSoup) + PostgreSQL.
- **Android**: Kotlin, Jetpack Compose + Material 3, MVVM/Clean Architecture, Retrofit/OkHttp (from Phase 2 on), Room (local cart in Phase 1, offline catalog cache from Phase 2), Hilt (DI), Coroutines/Flow, Coil (images).

See `plans/PROPOSAL.md` §2–4 for full rationale and the proposed screen list, and `plans/ROADMAP.md` for what ships when.

## Knowledge base

`knowledge/` is an Obsidian vault with notes on the company (`Компания/`) and the project (`Проект/`), cross-linked via `[[wiki-links]]`. Start at `knowledge/Home.md`. It duplicates some of what's in `plans/PROPOSAL.md` and this file but in a more granular, linkable form — prefer updating both when a documented fact changes (e.g. a resolved open question, a new architecture decision) so they don't drift apart.

## Session logs

`logs/` holds dated, chronological session logs (e.g. `logs/2026-11-03-session.md`) recording what was actually done in each work session — not a substitute for `plans/PROPOSAL.md` or `knowledge/`, which hold current-state facts and decisions. When starting a new substantial work session, add a new dated log file rather than appending indefinitely to an old one.
