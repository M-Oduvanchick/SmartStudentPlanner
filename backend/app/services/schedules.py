import asyncio
import hashlib
import logging
import re
from datetime import UTC, datetime
from typing import Protocol

from sqlalchemy.ext.asyncio import AsyncSession

from app.integrations.pnrpu import PnrpuExcelParser, ScheduleDocument, ScheduleParseError
from app.models.schedule import Schedule
from app.models.user import User
from app.repositories.schedules import ScheduleRepository
from app.schemas.schedule import ScheduleImportRequest

logger = logging.getLogger(__name__)


class ScheduleSource(Protocol):
    async def search_documents(self, group_name: str) -> list[ScheduleDocument]: ...

    async def download_document(self, document: ScheduleDocument) -> bytes: ...


class ScheduleDocumentNotFoundError(Exception):
    pass


class ScheduleNotSelectedError(Exception):
    pass


class ScheduleService:
    def __init__(self, session: AsyncSession) -> None:
        self.session = session
        self.schedules = ScheduleRepository(session)
        self.parser = PnrpuExcelParser()

    async def search_documents(
        self,
        group_name: str,
        source: ScheduleSource,
    ) -> list[ScheduleDocument]:
        return await source.search_documents(group_name)

    async def import_for_user(
        self,
        user: User,
        data: ScheduleImportRequest,
        source: ScheduleSource,
    ) -> Schedule:
        documents = await source.search_documents(data.group_name)
        requested_url = str(data.document_url)
        document = next((item for item in documents if item.url == requested_url), None)
        if document is None:
            raise ScheduleDocumentNotFoundError

        await self.schedules.lock_source(document.url)
        content = await source.download_document(document)
        schedule = await self._synchronize_document(
            document, data.group_name, content, hashlib.sha256(content).hexdigest()
        )
        user.schedule_id = schedule.id
        await self.session.commit()
        return schedule

    async def get_current(self, user: User) -> Schedule:
        if user.schedule_id is None:
            raise ScheduleNotSelectedError
        schedule = await self.schedules.get_full(user.schedule_id)
        if schedule is None:
            raise ScheduleNotSelectedError
        return schedule

    async def refresh_current(self, user: User, source: ScheduleSource) -> Schedule:
        schedule = await self.get_current(user)
        await self.schedules.lock_source(schedule.source_url)
        schedule = await self.get_current(user)
        document = ScheduleDocument(
            title=schedule.document_title,
            url=schedule.source_url,
        )
        content = await source.download_document(document)
        refreshed = await self._synchronize_document(
            document,
            schedule.group.name,
            content,
            hashlib.sha256(content).hexdigest(),
            schedule=schedule,
        )
        await self.session.commit()
        return refreshed

    async def refresh_selected_source(self, source_url: str, source: ScheduleSource) -> None:
        await self.schedules.lock_source(source_url)
        schedules = await self.schedules.list_selected_by_source(source_url)
        if not schedules:
            return

        document = ScheduleDocument(title=schedules[0].document_title, url=source_url)
        content = await source.download_document(document)
        source_hash = hashlib.sha256(content).hexdigest()
        for schedule in schedules:
            if source_hash == schedule.source_hash:
                schedule.synced_at = datetime.now(UTC)
                continue

            group_name = schedule.group.name
            document = ScheduleDocument(title=schedule.document_title, url=source_url)
            try:
                await self._synchronize_document(
                    document, group_name, content, source_hash, schedule=schedule
                )
            except ScheduleParseError as error:
                logger.warning(
                    "Cannot refresh schedule for %s from %s: %s", group_name, source_url, error
                )

        await self.session.commit()

    async def clear_current(self, user: User) -> None:
        user.schedule_id = None
        await self.session.commit()

    async def _synchronize_document(
        self,
        document: ScheduleDocument,
        group_name: str,
        content: bytes,
        source_hash: str,
        *,
        schedule: Schedule | None = None,
    ) -> Schedule:
        parsed = await asyncio.to_thread(
            self.parser.parse,
            content,
            group_name=group_name,
            source_url=document.url,
        )
        return await self.schedules.synchronize(
            document=document,
            parsed=parsed,
            normalized_group_name=self._normalize_group_name(parsed.group_name),
            source_hash=source_hash,
            synced_at=datetime.now(UTC),
            schedule=schedule,
        )

    @staticmethod
    def _normalize_group_name(group_name: str) -> str:
        return re.sub(r"\s+", "", group_name).casefold().replace("ё", "е")
