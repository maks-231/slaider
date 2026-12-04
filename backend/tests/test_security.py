import time

import jwt
import pytest

from app.config import JWT_ALGORITHM, JWT_SECRET_KEY
from app.security import create_access_token, decode_access_token, hash_password, verify_password


def test_hash_password_produces_different_hash_each_time():
    h1 = hash_password("secret123")
    h2 = hash_password("secret123")
    assert h1 != h2


def test_verify_password_accepts_correct_password():
    assert verify_password("secret123", hash_password("secret123"))


def test_verify_password_rejects_wrong_password():
    assert not verify_password("wrong", hash_password("secret123"))


def test_create_access_token_round_trips_subject():
    token = create_access_token("user-123")
    assert decode_access_token(token) == "user-123"


def test_decode_access_token_rejects_garbage():
    assert decode_access_token("not-a-real-token") is None


def test_decode_access_token_rejects_wrong_signature():
    bad_token = jwt.encode({"sub": "user-123"}, "wrong-secret", algorithm=JWT_ALGORITHM)
    assert decode_access_token(bad_token) is None


def test_decode_access_token_rejects_expired_token():
    expired = jwt.encode(
        {"sub": "user-123", "exp": time.time() - 10}, JWT_SECRET_KEY, algorithm=JWT_ALGORITHM
    )
    assert decode_access_token(expired) is None


def test_decode_access_token_rejects_missing_subject():
    token_without_sub = jwt.encode({}, JWT_SECRET_KEY, algorithm=JWT_ALGORITHM)
    assert decode_access_token(token_without_sub) is None
