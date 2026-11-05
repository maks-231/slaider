---
tags: [log]
---

# Лог сессии — 2026-11-04 (Фаза 3, шаг 3a: аккаунты и профиль)

## Решения перед стартом (`AskUserQuestion`)

- Фаза 3 делится на под-этапы, как и Фазы 1→2 — этот шаг покрывает только регистрацию/вход/личный кабинет
- Auth: **JWT** (не серверные сессии)
- Уведомление магазина о заявке: **пока не нужно** (откладывается на шаг с настоящим checkout)

## Backend (`backend/`)

- Добавлены `bcrypt` (хеширование паролей) и `PyJWT` (токены) в `requirements.txt`
- `python-dotenv` впервые реально подключён: `backend/.env` (gitignored) хранит `JWT_SECRET_KEY`
- Новая модель `User` (`models.py`) — первая таблица с app-generated PK (`uuid4().hex`), в отличие от `Category`/`Product`, чьи PK внешние
- `app/security.py` — хеширование/проверка пароля, выпуск/декодирование JWT, `get_current_user` FastAPI-зависимость
- Новые роуты в `main.py`: `POST /api/auth/register`, `POST /api/auth/login`, `GET`/`PUT /api/auth/me`
- `Base.metadata.create_all()` теперь вызывается при старте `main.py` — таблица `users` существует независимо от того, запускался ли скрейпер
- Проверено вручную через `curl`: регистрация (+ 409 на дубликат email), логин (+ 401 на неверный пароль), `/me` без токена (401) и с токеном, обновление профиля — все сценарии прошли

## Android

- Новый пакет `data/auth/`: `TokenStore` (DataStore Preferences), `AuthInterceptor` (добавляет `Authorization: Bearer`), `AuthRepository` (register/login/logout/updateProfile + `currentUser: StateFlow<User?>`, восстановление сессии на старте через `/me`, разлогин при 401), `AuthMappers.kt`
- `SlaiderApi` расширен эндпоинтами auth; новые DTO в `data/remote/dto/AuthDto.kt`
- `di/AppModule.kt` — провайдер `DataStore<Preferences>`; `di/NetworkModule.kt` — `AuthInterceptor` подключён к общему `OkHttpClient`
- `gradle/libs.versions.toml` — добавлена зависимость `androidx-datastore-preferences` (без шифрования — осознанное решение, т.к. backend и так без HTTPS на этом этапе)
- `ui/auth/LoginScreen.kt`+`LoginViewModel.kt`, `ui/auth/RegisterScreen.kt`+`RegisterViewModel.kt` — новые экраны по макетам Figma (`01-vhod.png`, `02-registraciya.png`)
- `ui/account/AccountStubScreen.kt` удалён целиком, заменён на `AccountScreen.kt`+`AccountViewModel.kt` — ветвление по `currentUser` (не залогинен → приглашение войти/зарегистрироваться; залогинен → профиль с инлайн-редактированием имени/телефона + «Выйти»)
- Пункты меню из Figma без своей реализации (История заказов, Отложенные товары, Способы оплаты, Контакты магазина, «Забыли пароль?») сознательно не показаны — появятся вместе со своими шагами

## Ручная проверка на устройстве

Полный флоу подтверждён на физическом телефоне (Samsung SM-G996B) поверх перезапущенного backend:
регистрация (QA Tester / qa.tester@example.com) → автологин → вкладка «Аккаунт» показывает профиль → редактирование имени на «QA Edited» → сохранение видно сразу → «Выйти» → вкладка «Аккаунт» снова показывает приглашение → вход тем же email/паролем → профиль с изменённым именем восстановился → **полный перезапуск приложения (`am force-stop` + заново)** → сессия сохранилась без повторного входа (токен в DataStore пережил рестарт).

## Известные ограничения (сознательные, не баги)

- Токен не шифруется в хранилище (обычный DataStore, не EncryptedSharedPreferences) — согласуется с текущим уровнем риска (нет HTTPS)
- Токен долгоживущий (30 дней), без refresh-flow
- Корзина всё ещё анонимная/локальная — синхронизация с аккаунтом не входила в этот шаг

## Текущее состояние на конец сессии

- Шаг 3a полностью реализован и проверен end-to-end
- `CLAUDE.md` обновлён: статус проекта, Android/backend module layout, новая секция «Phase 3a implementation notes»
- Backend по-прежнему только локально (`uvicorn ... --host 0.0.0.0 --port 8000`), перезапущен в рамках этой сессии, чтобы подхватить новый код
- Следующий шаг (по усмотрению пользователя) — любой из оставшихся кусков Фазы 3: wishlist, адреса доставки, синхронизация корзины с аккаунтом, настоящий checkout с заявкой на backend и уведомлением магазина, история заказов
