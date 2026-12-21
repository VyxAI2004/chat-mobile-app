from __future__ import annotations

from contextlib import AbstractContextManager
from typing import Any, Dict, Generic, List, Optional, TypeVar
from uuid import UUID

from pydantic import BaseModel

from app.core.logger import service_boundary
from app.core.unit_of_work import UnitOfWork
from app.models.base import Base as DeclarativeBase
from app.repositories.base import BaseRepository

ModelType = TypeVar("ModelType", bound=DeclarativeBase)
CreateSchemaType = TypeVar("CreateSchemaType", bound=BaseModel)
UpdateSchemaType = TypeVar("UpdateSchemaType", bound=BaseModel)


class BaseService(Generic[ModelType, CreateSchemaType, UpdateSchemaType]):
    def __init__(
        self,
        repository: BaseRepository[ModelType, CreateSchemaType, UpdateSchemaType],
        uow: UnitOfWork,
    ) -> None:
        self.repo = repository
        self.uow = uow

    def _transaction(self) -> AbstractContextManager[UnitOfWork]:
        return self.uow

    @service_boundary("Get Entity")
    def get(
        self,
        id: UUID,
        include_deleted: bool = False,
        options: Optional[List] = None,
    ) -> Optional[ModelType]:
        with self._transaction():
            return self.repo.get(
                id=id, include_deleted=include_deleted, options=options
            )

    @service_boundary("Get Multi Entities")
    def get_multi(
        self,
        *,
        skip: int = 0,
        limit: int = 100,
        filters: Optional[Dict] = None,
        order_by: Optional[List[str]] = None,
        options: Optional[List] = None,
        include_deleted: bool = False,
    ) -> List[ModelType]:
        with self._transaction():
            return self.repo.get_multi(
                skip=skip,
                limit=limit,
                filters=filters,
                order_by=order_by,
                options=options,
                include_deleted=include_deleted,
            )

    @service_boundary("Create Entity")
    def create(self, obj_in: CreateSchemaType | Dict[str, Any]) -> ModelType:
        with self._transaction():
            return self.repo.create(obj_in)

    @service_boundary("Update Entity")
    def update(
        self, id: UUID, obj_in: UpdateSchemaType | Dict[str, Any]
    ) -> Optional[ModelType]:
        with self._transaction():
            db_obj = self.repo.get(id)
            if not db_obj:
                return None
            return self.repo.update(db_obj, obj_in)

    @service_boundary("Delete Entity")
    def delete(self, id: UUID, hard: bool = False) -> bool:
        with self._transaction():
            if hard:
                return self.repo.hard_delete(id)
            return self.repo.soft_delete(id)

    @service_boundary("Count Entities")
    def count(
        self, filters: Optional[Dict] = None, include_deleted: bool = False
    ) -> int:
        with self._transaction():
            return self.repo.count(
                filters=filters, include_deleted=include_deleted
            )

    @service_boundary("Entity Exists")
    def exists(self, filters: Dict[str, Any]) -> bool:
        with self._transaction():
            return self.repo.exists(filters=filters)
