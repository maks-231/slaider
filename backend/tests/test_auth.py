def test_register_returns_token(client, register_user):
    resp = register_user()
    assert resp.status_code == 200
    assert "access_token" in resp.json()


def test_register_rejects_malformed_email(client, register_user):
    resp = register_user(email="not-an-email")
    assert resp.status_code == 422


def test_register_rejects_short_password(client, register_user):
    resp = register_user(password="short")
    assert resp.status_code == 422


def test_register_rejects_malformed_phone(client, register_user):
    resp = register_user(phone="abc")
    assert resp.status_code == 422


def test_register_rejects_duplicate_email(client, register_user):
    register_user(email="dupe@example.com", phone="+37360000001")
    resp = register_user(email="dupe@example.com", phone="+37360000002")
    assert resp.status_code == 409
    assert "Email" in resp.json()["detail"]


def test_register_rejects_duplicate_phone(client, register_user):
    register_user(email="first@example.com", phone="+37360000099")
    resp = register_user(email="second@example.com", phone="+37360000099")
    assert resp.status_code == 409
    assert "Phone" in resp.json()["detail"]


def test_login_succeeds_with_correct_password(client, register_user):
    register_user(email="login@example.com", password="correcthorse")
    resp = client.post(
        "/api/auth/login", json={"email": "login@example.com", "password": "correcthorse"}
    )
    assert resp.status_code == 200
    assert "access_token" in resp.json()


def test_login_rejects_wrong_password(client, register_user):
    register_user(email="login2@example.com", password="correcthorse")
    resp = client.post(
        "/api/auth/login", json={"email": "login2@example.com", "password": "wrongpassword"}
    )
    assert resp.status_code == 401


def test_login_rejects_unknown_email(client):
    resp = client.post(
        "/api/auth/login", json={"email": "nobody@example.com", "password": "whatever"}
    )
    assert resp.status_code == 401


def test_login_rejects_deactivated_account(client, register_user):
    token = register_user(email="gone@example.com", password="correcthorse").json()["access_token"]
    client.delete("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    resp = client.post(
        "/api/auth/login", json={"email": "gone@example.com", "password": "correcthorse"}
    )
    assert resp.status_code == 401


def test_login_rate_limited_after_too_many_attempts(client, register_user):
    register_user(email="limited@example.com", password="correcthorse")
    for _ in range(10):
        resp = client.post(
            "/api/auth/login", json={"email": "limited@example.com", "password": "wrongpassword"}
        )
        assert resp.status_code == 401

    resp = client.post(
        "/api/auth/login", json={"email": "limited@example.com", "password": "correcthorse"}
    )
    assert resp.status_code == 429


def test_get_me_requires_auth(client):
    resp = client.get("/api/auth/me")
    assert resp.status_code == 401


def test_get_me_returns_profile(auth_client):
    client, _ = auth_client(email="me@example.com", name="Me")
    resp = client.get("/api/auth/me")
    assert resp.status_code == 200
    body = resp.json()
    assert body["email"] == "me@example.com"
    assert body["name"] == "Me"
    assert "password_hash" not in body


def test_update_me_changes_name_and_phone(auth_client):
    client, _ = auth_client()
    resp = client.put("/api/auth/me", json={"name": "New Name", "phone": "+37369999999"})
    assert resp.status_code == 200
    body = resp.json()
    assert body["name"] == "New Name"
    assert body["phone"] == "+37369999999"


def test_deactivate_me_revokes_current_token_immediately(auth_client):
    client, token = auth_client()
    resp = client.delete("/api/auth/me")
    assert resp.status_code == 204

    resp2 = client.get("/api/auth/me", headers={"Authorization": f"Bearer {token}"})
    assert resp2.status_code == 401


def test_get_me_rejects_garbage_token(client):
    resp = client.get("/api/auth/me", headers={"Authorization": "Bearer garbage"})
    assert resp.status_code == 401


def test_update_fcm_token(auth_client):
    client, _ = auth_client()
    resp = client.put("/api/auth/me/fcm-token", json={"fcm_token": "abc123"})
    assert resp.status_code == 204
