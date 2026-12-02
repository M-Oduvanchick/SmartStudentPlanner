import asyncio
import logging

from sqlalchemy.exc import SQLAlchemyError

from app.core.config import settings
from app.db.session import async_session_factory, engine
from app.integrations.pnrpu import PnrpuScheduleClient, PnrpuScheduleError
from app.repositories.schedules import ScheduleRepository
from app.services.schedules import ScheduleService

logger = logging.getLogger(__name__)


async def refresh_pass() -> None:
    async with async_session_factory() as session:
        source_urls = await ScheduleRepository(session).list_selected_source_urls()

    logger.info("Checking %d selected PNRPU schedule files", len(source_urls))
    async with PnrpuScheduleClient() as source:
        for source_url in source_urls:
            try:
                async with async_session_factory() as session:
                    await ScheduleService(session).refresh_selected_source(source_url, source)
            except PnrpuScheduleError as error:
                logger.warning("Cannot refresh PNRPU schedule file %s: %s", source_url, error)
            except SQLAlchemyError:
                logger.exception("Cannot save PNRPU schedule file %s", source_url)


async def main() -> None:
    interval = settings.schedule_refresh_interval_seconds
    try:
        while True:
            delay = interval
            try:
                await refresh_pass()
            except SQLAlchemyError:
                logger.exception("Cannot read selected PNRPU schedules")
                delay = min(interval, 60)
            await asyncio.sleep(delay)
    finally:
        await engine.dispose()


if __name__ == "__main__":
    logging.basicConfig(level=logging.INFO, format="%(asctime)s %(levelname)s %(message)s")
    asyncio.run(main())
