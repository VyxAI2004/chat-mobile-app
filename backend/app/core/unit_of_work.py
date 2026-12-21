import logging
from contextlib import AbstractContextManager

from sqlalchemy.orm import Session

from app.repositories import (
    ConversationMemberRepository,
    ConversationRepository,
    MessageReceiptRepository,
    MessageRepository,
    UserRepository,
)

logger = logging.getLogger(__name__)


class UnitOfWork(AbstractContextManager):

    def __init__(self, db: Session, read_only: bool = False):
        self.db: Session = db
        self.read_only = read_only
        self._committed = False
        self.users = UserRepository(db)
        self.conversations = ConversationRepository(db)
        self.conversation_members = ConversationMemberRepository(db)
        self.messages = MessageRepository(db)
        self.message_receipts = MessageReceiptRepository(db)

    def __call__(self):
        return self

    def __enter__(self):
        logger.debug("Entering UnitOfWork (read_only=%s)", self.read_only)
        return self

    def __exit__(self, exc_type, exc_value, traceback):
        try:
            if exc_type is not None:
                logger.debug("UnitOfWork exiting with exception; rolling back")
                self._safe_rollback()
                return False

            if self.read_only:
                logger.debug("UnitOfWork read-only: rolling back to discard changes")
                self._safe_rollback()
            else:
                logger.debug("UnitOfWork committing transaction")
                self.db.commit()
                self._committed = True
        except Exception:
            logger.exception("Error occurred during UnitOfWork exit processing")
            self._safe_rollback()
            raise

    def _safe_rollback(self) -> None:
        try:
            self.db.rollback()
        except Exception:
            logger.exception("UnitOfWork rollback failed")

    def commit(self):
        logger.debug("UnitOfWork explicit commit")
        self.db.commit()
        self._committed = True

    def rollback(self):
        logger.debug("UnitOfWork explicit rollback")
        self.db.rollback()
