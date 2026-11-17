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
"""

# app category id -> list of root category_id values (each root's full
# subtree is included — see expand_category_roots() in queries.py)
CATEGORY_ROOTS: dict[str, list[int]] = {
    "laptops": [7323, 7324, 7325, 7326, 7327, 7328, 7330, 8976, 10023708],
    "desktops": [7332],
    "networking": [94840],
    "appliances": [10015249, 10010727],
    "surveillance": [10009393],
    "audio": [3209, 2262, 95742],
}
