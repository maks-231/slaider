"""Run the full catalog scrape and populate catalog.db.

Usage: python -m app.scraper.run
"""

from app.config import CATEGORY_MAP
from app.db import SessionLocal, engine
from app.models import Base, Category, Product
from app.scraper.categories import collect_product_urls
from app.scraper.product_detail import parse_product


def run() -> None:
    Base.metadata.create_all(engine)
    db = SessionLocal()

    try:
        for category_id, category_info in CATEGORY_MAP.items():
            db.merge(
                Category(
                    id=category_id,
                    title=category_info["title"],
                    icon=category_info["icon"],
                )
            )
        db.commit()

        for category_id, category_info in CATEGORY_MAP.items():
            print(f"\n== {category_info['title']} ({category_id}) ==")
            seen_product_ids: set[str] = set()

            for seed_path in category_info["paths"]:
                print(f"  scanning {seed_path} ...")
                urls = collect_product_urls(seed_path)
                print(f"    found {len(urls)} product URLs")

                for url in urls:
                    try:
                        data = parse_product(url, category_id)
                    except Exception as exc:  # noqa: BLE001 - keep scraping on per-product failure
                        print(f"    FAILED {url}: {exc}")
                        continue

                    if data is None:
                        print(f"    SKIP (unparsable) {url}")
                        continue
                    if data["id"] in seen_product_ids:
                        continue
                    seen_product_ids.add(data["id"])

                    db.merge(Product(**data))
                    price = data["price_lei"]
                    print(f"    {data['id']}  {data['title'][:60]!r}  {price} Lei")

            db.commit()

        total = db.query(Product).count()
        print(f"\nDone. {total} products in catalog.db")
    finally:
        db.close()


if __name__ == "__main__":
    run()
