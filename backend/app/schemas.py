from datetime import datetime

from pydantic import BaseModel, ConfigDict, EmailStr, Field

PHONE_PATTERN = r"^\+?[0-9]{8,15}$"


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
    subcategory: str | None
    title: str
    price_lei: int | None
    availability: str
    stock_quantity: int | None
    description: str | None
    image_url: str | None


class RegisterRequest(BaseModel):
    name: str
    email: EmailStr
    phone: str = Field(pattern=PHONE_PATTERN)
    password: str = Field(min_length=8)


class LoginRequest(BaseModel):
    email: str
    password: str


class ProfileUpdateRequest(BaseModel):
    name: str
    phone: str = Field(pattern=PHONE_PATTERN)


class FcmTokenRequest(BaseModel):
    fcm_token: str


class UserOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: str
    name: str
    email: str
    phone: str


class TokenResponse(BaseModel):
    access_token: str
    token_type: str = "bearer"


class OrderItemCreate(BaseModel):
    product_id: str
    quantity: int = Field(gt=0, le=99)


class OrderCreateRequest(BaseModel):
    delivery_method: str
    delivery_label: str
    payment_method: str
    payment_label: str
    contact_name: str
    contact_phone: str
    delivery_address: str | None = None
    clarify_address_with_operator: bool = False
    items: list[OrderItemCreate]


class OrderItemOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    product_id: str
    title: str
    price_lei: int
    quantity: int


class OrderOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    id: int
    status: str
    delivery_label: str
    payment_label: str
    contact_name: str
    contact_phone: str
    delivery_address: str | None
    clarify_address_with_operator: bool
    total_lei: int
    created_at: datetime
    items: list[OrderItemOut]


class CartItemOut(BaseModel):
    model_config = ConfigDict(from_attributes=True)

    product_id: str
    quantity: int


class CartSetQuantityRequest(BaseModel):
    quantity: int
