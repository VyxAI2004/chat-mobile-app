from uuid import uuid4

from sqlalchemy.dialects import postgresql

from app.repositories.message import MessageRepository


class _Result:
    def scalars(self):
        return self

    def all(self):
        return []


class _CapturingSession:
    statement = None

    def execute(self, statement):
        self.statement = statement
        return _Result()


def test_message_cursor_includes_id_tiebreak_for_equal_timestamps() -> None:
    session = _CapturingSession()
    repository = MessageRepository(session)

    repository.list_before(
        uuid4(),
        before_ms=1_700_000_000_000,
        before_id=uuid4(),
        limit=50,
    )

    sql = str(session.statement.compile(dialect=postgresql.dialect()))

    assert "server_time_ms <" in sql
    assert "server_time_ms =" in sql
    assert "messages.id <" in sql
    assert "ORDER BY messages.server_time_ms DESC, messages.id DESC" in sql
