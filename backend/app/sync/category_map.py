"""Maps each app category to the real CS-Cart category_id(s) that belong to it.

Replaces the HTML-scraper's path-based app/config.py CATEGORY_MAP["paths"].
Resolved once by hand against a local copy of the real slaider_cscart database
(2026-11-17) — see plans/CSCART-API-FINDINGS.md for how `cscart_categories.id_path`
works. Each entry lists the *root* category id(s) for that app bucket; the SQL
in queries.py expands each root to its full subtree via id_path.

Laptops deliberately excludes the "Аксессуары для ноутбуков" branch (bags,
chargers, cooling pads) under category_id 9039 — same scope as the old
scraper's CATEGORY_MAP, which only listed brand paths, not accessories.
Audio deliberately excludes "Микрофоны"/"Диктофоны"/"Media, DVD плэер" under
the shared parent 3111 — not headphones/speakers, out of app scope.

**Expanded 2026-11-19 to cover every real top-level category** (user
decision — the original 6 were a deliberate Phase 2 representative slice,
not the full site). Surveyed every `cscart_categories` row with
`parent_id = 0` and `status = 'A'` directly against the real DB
(2026-11-19) to find what was still missing:
- 7 entirely new app categories added, one per previously-uncovered real
  top-level branch: `components` (83976, "Комплектующие к компьютерам" —
  RAM/HDD/GPU/motherboards/monitors/etc, by far the biggest at 1141
  products), `accessories` (8949, "Аксессуары IT"), `peripherals` (8952,
  "Периферийные устройства"), `office` (30738, "Офисное оборудование"),
  `gadgets` (10024818, "Гаджеты"), `phones` (10015250, "Телефоны
  мобильные / Планшеты"), `tvs` (10015248, "Телевизоры").
- Two tiny real branches were folded into an *existing* app category
  instead of getting their own (not worth a new Android icon/enum value
  for a handful of products): IMOU cameras (10040699, 5 products) joined
  `surveillance` alongside the existing EZVIZ root; air conditioners
  (83081, "COMFORT / Кондиционеры", 14 products) joined `appliances`.
- Two real top-level rows were deliberately *excluded*, not missed:
  `category_id` 1 ("Хиты") and 2 ("Новинки") are promotional/virtual
  groupings (best-sellers / new-arrivals carousels), not a distinct
  product taxonomy branch — their products already live under one of the
  real categories above too, so including them would just double-count,
  not add coverage.
"""

# app category id -> list of root category_id values (each root's full
# subtree is included — see expand_category_roots() in queries.py)
CATEGORY_ROOTS: dict[str, list[int]] = {
    "laptops": [7323, 7324, 7325, 7326, 7327, 7328, 7330, 8976, 10023708],
    "desktops": [7332],
    "networking": [94840],
    "appliances": [10015249, 10010727, 83081],
    "surveillance": [10009393, 10040699],
    "audio": [3209, 2262, 95742],
    "components": [83976],
    "accessories": [8949],
    "peripherals": [8952],
    "office": [30738],
    "gadgets": [10024818],
    "phones": [10015250],
    "tvs": [10015248],
}
