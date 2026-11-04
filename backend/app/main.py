from fastapi import Depends, FastAPI, HTTPException
from sqlalchemy.orm import Session

from app.db import get_db
from app.models import Category, Product
from app.schemas import CategoryOut, ProductOut

app = FastAPI(title="Slaider catalog proxy", version="0.1.0")


@app.get("/api/health")
def health():
    return {"status": "ok"}


@app.get("/api/categories", response_model=list[CategoryOut])
def list_categories(db: Session = Depends(get_db)):
    return db.query(Category).all()


@app.get("/api/categories/{category_id}/products", response_model=list[ProductOut])
def list_category_products(
    category_id: str,
    brand: str | None = None,
    db: Session = Depends(get_db),
):
    if db.get(Category, category_id) is None:
        raise HTTPException(status_code=404, detail="Category not found")

    query = db.query(Product).filter(Product.category_id == category_id)
    if brand:
        query = query.filter(Product.brand == brand)
    return query.all()


@app.get("/api/products/{product_id}", response_model=ProductOut)
def get_product(product_id: str, db: Session = Depends(get_db)):
    product = db.get(Product, product_id)
    if product is None:
        raise HTTPException(status_code=404, detail="Product not found")
    return product


@app.get("/api/products/{product_id}/related", response_model=list[ProductOut])
def get_related_products(product_id: str, db: Session = Depends(get_db)):
    product = db.get(Product, product_id)
    if product is None:
        raise HTTPException(status_code=404, detail="Product not found")

    return (
        db.query(Product)
        .filter(Product.category_id == product.category_id, Product.id != product_id)
        .limit(6)
        .all()
    )


@app.get("/api/search", response_model=list[ProductOut])
def search_products(q: str, db: Session = Depends(get_db)):
    needle = f"%{q.strip()}%"
    return db.query(Product).filter(Product.title.ilike(needle)).limit(50).all()
