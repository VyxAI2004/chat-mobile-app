from datetime import datetime, timezone
from uuid import uuid4

from sqlalchemy.dialects import postgresql
from sqlalchemy.sql.dml import Update

from app.repositories.message_receipt import MessageReceiptRepository


class _CapturingSession:
    statement = None

    def execute(self, statement):
        self.statement = statement

    def flush(self):
        pass


def test_mark_read_query_uses_composite_boundary_without_row_limit() -> None:
    session = _CapturingSession()
    repository = MessageReceiptRepository(session)

    repository.mark_read_through(
        conversation_id=uuid4(),
        user_id=uuid4(),
        server_time_ms=1_700_000_000_000,
        message_id=uuid4(),
        read_at=datetime.now(timezone.utc),
    )

    statement = session.statement
    sql = str(statement.compile(dialect=postgresql.dialect()))

    assert isinstance(statement, Update)
    assert "server_time_ms <" in sql
    assert "server_time_ms =" in sql
    assert "messages.id <=" in sql
    assert "read_at IS NULL" in sql
    assert " LIMIT " not in sql
