# Ứng dụng Chat — Android (Java) + FastAPI Backend

Đồ án cuối kỳ môn **Lập trình di động Android**: ứng dụng nhắn tin thời gian thực
gồm client Android (Java) và backend FastAPI + PostgreSQL + WebSocket.

## Yêu cầu hệ thống

- **Git**
- **Python >= 3.11, < 3.13** (khuyến nghị 3.12)
- **Poetry 2.x**
- **Docker + Docker Compose v2** (để chạy PostgreSQL local)
- **Android Studio** (cho client Android)

## Cài đặt và chạy backend (môi trường local)

### 1. Clone repo

```bash
git clone https://github.com/VyxAI2004/chat-mobile-app.git
cd chat-mobile-app/backend
```

Tạo file `.env` từ mẫu (file `.env` đã được gitignore, không commit lên repo):


### 2. PostgreSQL Docker

```bash
docker compose up -d postgres
docker compose ps
```

Mặc định PostgreSQL nghe ở host port **5433** (lấy từ biến `DB_PORT` trong `.env`) để tránh trùng với PostgreSQL cài local ở 5432.

### 3. Cài dependencies bằng Poetry

```bash
poetry install
```

### 4. Tạo bảng bằng Alembic migration

```bash
poetry run alembic upgrade head
poetry run alembic current
```

### 5. Chạy server

```bash
poetry run uvicorn main:app --host 0.0.0.0 --port 8000 --reload
```

> **Android Emulator:** chạy server ở cổng 8080 (`--port 8080`) và cấu hình base URL trong app là `http://10.0.2.2:8080/api/`, WebSocket là `ws://10.0.2.2:8080/ws?token=<JWT>`.

## Chạy backend bằng Docker

Image backend có sẵn entrypoint tự chạy `alembic upgrade head` mỗi lần khởi động:

```bash
docker build -t chatapp-backend .
docker run --rm -p 8000:8000 --env-file .env chatapp-backend
```

Lưu ý: khi backend chạy trong container mà PostgreSQL ở máy host, đặt `DB_HOST=host.docker.internal` (Windows/macOS) thay vì `localhost`.


## Biến môi trường chính

Xem đầy đủ trong `backend/.env.example`. Các biến bắt buộc gồm `DB_USER`, `DB_PASSWORD`, `DB_HOST`, `DB_PORT`, `DB_NAME`, `JWT_SECRET_KEY`, `JWT_REFRESH_SECRET_KEY`, `JWT_ALGORITHM` và hai biến thời hạn token (`JWT_ACCESS_TOKEN_EXPIRE_WEEKS`, `JWT_REFRESH_TOKEN_EXPIRE_WEEKS`).

## API chính của backend

REST (prefix `/api`, xác thực bằng header `Authorization: Bearer <token>`):

- `POST /api/auth/register` · `POST /api/auth/login`
- `GET/PATCH /api/users/me` · `GET /api/users/search?phone=&q=`
- `GET/POST /api/conversations`
- `GET/POST /api/conversations/{id}/messages?before=&limit=` (gửi tin trùng `client_id` trả 200 với bản ghi cũ)
- `POST /api/conversations/{id}/read`
- `POST /api/media/upload` · `GET /api/media/{tên file}` (chỉ thành viên hội thoại tải được)

WebSocket: `ws://<host>/ws?token=<JWT>` — gửi `{"type":"ping"}` nhận `{"type":"pong"}`; server phát `message.created` và `receipt.updated`; token không hợp lệ bị đóng với code `4401`.

## Cấu trúc thư mục

```
backend/
  app/
    models/        # SQLAlchemy models + enums dùng chung ở app/shared/
    schemas/dto/   # DTO request/response
    repositories/  # tầng truy vấn dữ liệu
    core/          #Unit of Work, security (JWT/bcrypt), database, logging
    services/      # nghiệp vụ (auth, user, conversation, message, media)
    api/
      controllers/ # endpoint REST + WebSocket
      dependencies/# get_current_user, factories cho services
  migrations/      # Alembic migrations
  docker-compose.yml
  Dockerfile
android/           # client Android (đang phát triển)
```

## Khai báo sử dụng công cụ AI

Tuân thủ quy định liêm chính học thuật của học phần, sinh viên khai báo minh bạch việc sử dụng công cụ AI hỗ trợ học tập và tăng tốc phát triển ở các hạng mục:

- Tối ưu giữ trạng thái khi xoay màn hình (`InboxFilter`, `InboxViewModel`, `AuthViewModel`, `ChatInfoViewModel`, `UserProfileViewModel`, `EditProfileActivity`).
- Tải và cache ảnh đại diện (`AvatarLoader`).
- Chủ đề gradient đoạn chat (`ChatTheme`, `ChatThemePickerSheet`).
- Gọi thoại qua WebSocket (`VoiceCallEngine`, `CallManager`, `CallActivity`, `CallRingProgressView`, `CallLogFormatter`).
- Bổ sung bộ Unit Test (Android JUnit & Backend Pytest).

Toàn bộ mã nguồn đã được kiểm tra, chạy thử nghiệm trực tiếp và nắm vững luồng hoạt động để giải thích khi vấn đáp.
