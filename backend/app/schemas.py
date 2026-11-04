from pydantic import BaseModel, ConfigDict


class CategoryOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    title: str
    icon: str


class ProductOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    category_id: str
    brand: str | None
    title: str
    price_lei: int | None
    availability: str
    stock_quantity: int | None
    description: str | None
    image_url: str | None
    source_url: str
