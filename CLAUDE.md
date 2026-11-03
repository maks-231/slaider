# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project status

This repository is **pre-implementation**. No Android project (no Gradle files, no source code) has been scaffolded yet. The only content is a planning document at `plans/PROPOSAL.md`. There are currently no build, lint, or test commands because there is no buildable project.

When code is eventually scaffolded here, update this file with the real build/lint/test commands (e.g. `./gradlew assembleDebug`, `./gradlew testDebugUnitTest`, `./gradlew lint`) and module layout — do not invent them in the meantime.

## What this project is

An Android app for **slaider.md**, an IT/electronics retailer in Moldova (CS-Cart-based online store). The app should let users create an account, browse the product catalog, view prices/descriptions, add items to a cart, and complete purchases.

Full analysis of the source website and the proposed architecture, tech stack, screen list, and sequencing live in `plans/PROPOSAL.md` — read it before starting any implementation work. Key points from that document:

- **Source site runs on CS-Cart. No CS-Cart admin/API access is available (confirmed) — the integration path is HTML scraping, not the official REST API.** Normal catalog/product pages are public and unauthenticated (no key needed to browse them in a browser), so scraping them is viable. A backend proxy is required: it scrapes/caches the catalog and exposes its own JSON API to the Android app. Because there's no real CS-Cart API access, the app's user accounts, cart, and "orders" are **not** real CS-Cart accounts/orders — accounts/carts live in the proxy's own database, and checkout produces an order *request* (e.g. notified to the store via email/Telegram) rather than a real CS-Cart order created through an API.
- **Site supports RU/RO languages and MDL/USD currencies**, but the app's MVP ships **Russian-only** (confirmed decision) — no in-app language switcher until a later phase; currency switching (MDL/USD) is still in scope for MVP.
- **No online card payment in MVP (confirmed decision).** The live site only shows in-person card payment at the Bălți branch. The app's MVP supports only "cash on delivery" and "bank transfer" (as an order request, no acquiring integration). Real online card acquiring (e.g. maib ecommerce) is an explicit stage-2 candidate, not part of MVP.
- **Delivery options to support**: in-store pickup, Bălți/Chișinău delivery, SlaideR courier (northern Moldova), Nova Poshta nationwide.
- **No installment/credit calculator in MVP (confirmed decision)** — Microinvest/Iute Credit/Easy Credit integration deferred to stage 2.
- **Android only, no iOS planned (confirmed decision)** — write plain Kotlin/Jetpack Compose; no need to hedge toward Kotlin Multiplatform.
- **No existing brand kit (confirmed decision)** — the app's visual design is derived from the current site's style (blue accent, minimal look), not a pre-existing brand guide.

## Open decisions

All items previously listed in `plans/PROPOSAL.md` §5 are now resolved — see that section for the full rationale behind each decision. Nothing is currently blocking implementation on product-direction grounds.

## Recommended stack (proposed, not yet committed)

- **Backend proxy** (new, required because there's no CS-Cart API): scrapes/caches the site's catalog, serves it as JSON, and owns the app's own user accounts/carts/order-requests. Stack not yet fixed — proposal suggests Node.js/TypeScript or Python + an HTML scraper (Cheerio/BeautifulSoup) + PostgreSQL.
- **Android**: Kotlin, Jetpack Compose + Material 3, MVVM/Clean Architecture, Retrofit/OkHttp, Room (offline catalog cache), Hilt (DI), Coroutines/Flow, Coil (images).

See `plans/PROPOSAL.md` §2–4 for full rationale and the proposed MVP screen list.

## Knowledge base

`knowledge/` is an Obsidian vault with notes on the company (`Компания/`) and the project (`Проект/`), cross-linked via `[[wiki-links]]`. Start at `knowledge/Home.md`. It duplicates some of what's in `plans/PROPOSAL.md` and this file but in a more granular, linkable form — prefer updating both when a documented fact changes (e.g. a resolved open question, a new architecture decision) so they don't drift apart.

## Session logs

`logs/` holds dated, chronological session logs (e.g. `logs/2026-11-03-session.md`) recording what was actually done in each work session — not a substitute for `plans/PROPOSAL.md` or `knowledge/`, which hold current-state facts and decisions. When starting a new substantial work session, add a new dated log file rather than appending indefinitely to an old one.
