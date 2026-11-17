"""Read-only connection to the real CS-Cart database (slaider_cscart).

Separate engine from app/db.py's catalog.db — this one only ever runs SELECTs
against the client's data; nothing in this package writes to it.
"""

from sqlalchemy import create_engine
from sqlalchemy.orm import sessionmaker

from app.config import (
    CSCART_DB_HOST,
    CSCART_DB_NAME,
    CSCART_DB_PASSWORD,
    CSCART_DB_PORT,
    CSCART_DB_USER,
)

CSCART_DATABASE_URL = (
    f"mysql+pymysql://{CSCART_DB_USER}:{CSCART_DB_PASSWORD}"
    f"@{CSCART_DB_HOST}:{CSCART_DB_PORT}/{CSCART_DB_NAME}"
)

cscart_engine = create_engine(CSCART_DATABASE_URL)
CscartSessionLocal = sessionmaker(bind=cscart_engine, autoflush=False, autocommit=False)
