from datetime import datetime, timedelta

import httpx


class Planner:
    def __init__(self, api_client):
        self.api_client = api_client

    def get_active_tasks_count(self):
        tasks = self.api_client.get_tasks()
        return sum(1 for task in tasks if not task.get("is_completed", False))

    def get_nearest_deadline(self):
        """Ближайший дедлайн среди незавершённых задач и домашних заданий.

        Возвращает dict с ключами: title, due_at, kind ('task' | 'homework').
        """
        now = datetime.now().astimezone()
        candidates = []

        for task in self.api_client.get_tasks():
            if task.get("is_completed", False):
                continue
            due = self._parse_datetime(task.get("due_at"))
            if due and due >= now:
                candidates.append({
                    "title": task.get("title", ""),
                    "due_at": task.get("due_at"),
                    "kind": "task",
                    "_dt": due,
                })

        for hw in self.api_client.get_homeworks():
            if hw.get("is_completed", False):
                continue
            due = self._parse_datetime(hw.get("deadline"))
            if due and due >= now:
                candidates.append({
                    "title": hw.get("subject", ""),
                    "due_at": hw.get("deadline"),
                    "kind": "homework",
                    "_dt": due,
                })

        if not candidates:
            return None

        nearest = min(candidates, key=lambda item: item["_dt"])
        nearest.pop("_dt", None)
        return nearest

    def get_nearest_lesson(self):
        try:
            schedule = self.api_client.get_schedule()
        except httpx.HTTPStatusError as error:
            if error.response.status_code == 404:
                return None
            raise

        lessons = schedule.get("lessons", [])
        if not lessons:
            return None

        now = datetime.now().astimezone()
        candidates = []
        for lesson in lessons:
            lesson_time = self._next_lesson_datetime(
                lesson["weekday"], lesson["start_time"], now
            )
            candidates.append((lesson_time, lesson))

        candidates.sort(key=lambda item: item[0])
        return candidates[0][1]

    @staticmethod
    def _parse_datetime(value):
        if not value:
            return None
        return datetime.fromisoformat(str(value).replace("Z", "+00:00"))

    @staticmethod
    def _next_lesson_datetime(weekday, start_time, now):
        days_ahead = (weekday - now.isoweekday()) % 7
        hour, minute = map(int, str(start_time)[:5].split(":"))
        lesson_date = now.date() + timedelta(days=days_ahead)
        lesson_datetime = datetime(
            lesson_date.year, lesson_date.month, lesson_date.day,
            hour, minute, tzinfo=now.tzinfo,
        )
        if lesson_datetime < now:
            lesson_datetime += timedelta(days=7)
        return lesson_datetime
