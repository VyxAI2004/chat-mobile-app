# Project Specification: Chat App (Android & Backend)

## Architecture & Tech Stack
- **Client**: Android (Java, Material 3, View-based UI with Navigation components, minSdk 26, compile/targetSdk 36, Room with `exportSchema = true`, Retrofit, OkHttp, WebSocket, WorkManager).
- **Backend**: Python FastAPI, PostgreSQL, SQLAlchemy, Alembic, WebSockets.
- **Localization**: English (`values/`) and Vietnamese (`values-vi/`).
- **Data persistence**: Room local database with explicit JSON schema tracking in `app/schemas/`.
