"""Run the full catalog scrape and populate catalog.db.

Usage: python -m app.scraper.run
"""

from app.config import CATEGORY_MAP
from app.db import SessionLocal, engine
from app.models import Base, Category, CategoryTranslation, Product, ProductTranslation
from app.scraper.categories import collect_product_urls
from app.scraper.product_detail import parse_product


def run() -> None:
    Base.metadata.create_all(engine)
    db = SessionLocal()

    try:
        for category_id, category_info in CATEGORY_MAP.items():
            db.merge(Category(id=category_id, icon=category_info["icon"]))
            db.merge(
                CategoryTranslation(
                    category_id=category_id, lang_code="ru", title=category_info["title"]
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

                    title = data.pop("title")
                    description = data.pop("description", None)
                    db.merge(Product(**data))
                    db.merge(
                        ProductTranslation(
                            product_id=data["id"],
                            lang_code="ru",
                            title=title,
                            description=description,
                        )
                    )
                    price = data["price_lei"]
                    print(f"    {data['id']}  {title[:60]!r}  {price} Lei")

            db.commit()

        total = db.query(Product).count()
        print(f"\nDone. {total} products in catalog.db")
    finally:
        db.close()


if __name__ == "__main__":
    run()
