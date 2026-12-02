# Smart Student Planner Backend

Backend реализован на FastAPI, SQLAlchemy и PostgreSQL. Текущий этап включает
регистрацию, вход по username или email, JWT-аутентификацию, задачи, домашние
задания, заметки и модуль загрузки Excel-расписания ПНИПУ.

## Запуск через Docker Compose

Из корня репозитория:

```bash
JWT_SECRET_KEY="replace-with-a-random-secret-at-least-32-characters" docker compose up --build
```

После запуска доступны:

- API: <http://localhost:8000>;
- Swagger UI: <http://localhost:8000/docs>;
- health check: <http://localhost:8000/health>.

Миграции применяются автоматически перед запуском backend.

## Локальная разработка

```bash
cd backend
python -m venv .venv
source .venv/bin/activate
pip install -e '.[dev]'
cp .env.example .env
alembic upgrade head
uvicorn app.main:app --reload
```

Проверки:

```bash
pytest
ruff check .
ruff format --check .
```

## REST API

- `POST /api/v1/auth/register` - регистрация;
- `POST /api/v1/auth/login` - получение JWT access token;
- `GET /api/v1/users/me` - данные авторизованного пользователя;
- `POST /api/v1/tasks` - создание задачи;
- `GET /api/v1/tasks` - список задач текущего пользователя;
- `GET /api/v1/tasks/{task_id}` - получение задачи;
- `PATCH /api/v1/tasks/{task_id}` - изменение задачи и отметка выполнения;
- `DELETE /api/v1/tasks/{task_id}` - удаление задачи;
- `POST /api/v1/homeworks` - создание домашнего задания;
- `GET /api/v1/homeworks` - список домашних заданий текущего пользователя;
- `GET /api/v1/homeworks/{homework_id}` - получение домашнего задания;
- `PATCH /api/v1/homeworks/{homework_id}` - изменение ДЗ и отметка выполнения;
- `DELETE /api/v1/homeworks/{homework_id}` - удаление домашнего задания;
- `POST /api/v1/notes` - создание заметки;
- `GET /api/v1/notes` - список заметок текущего пользователя;
- `GET /api/v1/notes/{note_id}` - получение заметки;
- `PATCH /api/v1/notes/{note_id}` - изменение заметки или её привязки;
- `DELETE /api/v1/notes/{note_id}` - удаление заметки;
- `GET /health` - проверка доступности приложения.

Все методы задач, ДЗ и заметок требуют Bearer-токен. Даты `due_at`, `reminder_at`
и `deadline` передаются в ISO 8601 с часовым поясом, например
`2026-12-01T10:30:00+05:00`.

Заметка может быть самостоятельной либо содержать одну привязку: `task_id` или
`homework_id`. Привязка к занятию будет добавлена вместе с API расписания.

## Импорт расписания ПНИПУ

`PnrpuScheduleClient` выполняет поиск по официальной странице
`https://pstu.ru/student/schedule/?search=<группа>`, извлекает ссылки на XLSX и
безопасно загружает выбранный файл. Источник и ограничения на загрузку задаются
переменными `PNRPU_*` из `.env.example`.

`PnrpuExcelParser` преобразует книгу в нормализованное расписание: учебный год,
семестр, дату начала, группу и занятия с днём недели, временем, недельной
периодичностью, типом, преподавателем и аудиторией. Расписание сохраняется в
PostgreSQL и может совместно использоваться несколькими пользователями.

Эндпоинты расписания:

- `GET /api/v1/schedule/documents?group_name=...` - поиск XLSX группы;
- `POST /api/v1/schedule/import` - импорт файла и выбор расписания;
- `GET /api/v1/schedule` - выбранное расписание с занятиями;
- `POST /api/v1/schedule/refresh` - повторная синхронизация XLSX;
- `DELETE /api/v1/schedule` - сброс выбора пользователя.

Для импорта сначала выполняется поиск документов, затем URL выбранного результата
передаётся вместе с `group_name` в `POST /api/v1/schedule/import`.

### Периодическая проверка расписания

Docker Compose запускает процесс `schedule-refresh` после того, как backend
применит миграции и станет доступен. Первая проверка выполняется при запуске,
затем между завершением одного прохода и началом следующего проходит
`SCHEDULE_REFRESH_INTERVAL_SECONDS` секунд (по умолчанию `21600`, то есть 6 часов).
Для Compose интервал можно задать в окружении или в `.env` в корне проекта.
При локальной разработке после `alembic upgrade head` из `backend/` можно
запустить отдельный процесс командой `python -m app.schedule_refresh`.

Процесс проверяет XLSX по сохранённым URL расписаний, которые выбрал хотя бы
один пользователь. Каждый URL скачивается один раз за проход. Если файл
изменился, обновляются занятия групп, которые удалось прочитать. При ошибке
скачивания или разбора последнее сохранённое расписание остаётся доступным.
Если ПНИПУ публикует XLSX по новому URL, его можно выбрать через обычный импорт.
