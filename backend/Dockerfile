FROM python:3.11-slim-bookworm

ENV PYTHONDONTWRITEBYTECODE=1 \
    PYTHONUNBUFFERED=1 \
    POETRY_VIRTUALENVS_CREATE=false

WORKDIR /app

RUN pip install --no-cache-dir poetry==2.1.3

COPY pyproject.toml poetry.lock ./
RUN poetry install --only main --no-root --no-interaction --no-ansi

RUN addgroup --system --gid 10001 chatapp \
    && adduser --system --uid 10001 --ingroup chatapp --home /home/chatapp chatapp \
    && mkdir -p /var/lib/chatapp/parse-cache \
    && chown -R chatapp:chatapp /app /var/lib/chatapp /home/chatapp

COPY --chown=chatapp:chatapp app ./app
COPY --chown=chatapp:chatapp main.py app_environment.py alembic.ini ./
COPY --chown=chatapp:chatapp migrations ./migrations
COPY --chown=chatapp:chatapp docker-entrypoint.sh /usr/local/bin/docker-entrypoint.sh

RUN chmod +x /usr/local/bin/docker-entrypoint.sh

USER chatapp

EXPOSE 8000

ENTRYPOINT ["/usr/local/bin/docker-entrypoint.sh"]
CMD ["uvicorn", "main:app", "--host", "0.0.0.0", "--port", "8000", "--workers", "1"]
