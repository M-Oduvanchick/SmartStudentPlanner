from datetime import datetime, timedelta


class Planner:
    def __init__(self, api_client):
        self.api_client = api_client

    def get_active_tasks_count(self):
        tasks = self.api_client.get_tasks()

        return sum(
            1
            for task in tasks
            if not task.get("is_completed", False)
        )

    def get_nearest_deadline(self):
        tasks = self.api_client.get_tasks()

        now = datetime.now().astimezone()

        active_tasks = [
            task
            for task in tasks
            if not task.get("is_completed", False)
            and self._parse_datetime(task.get("due_at")) >= now
        ]

        if not active_tasks:
            return None

        return min(
            active_tasks,
            key=lambda task: self._parse_datetime(task["due_at"]),
        )

    def get_nearest_lesson(self):
        schedule = self.api_client.get_schedule()
        lessons = schedule.get("lessons", [])

        if not lessons:
            return None

        now = datetime.now().astimezone()

        candidates = []

        for lesson in lessons:
            weekday = lesson["weekday"]
            start_time = lesson["start_time"]

            lesson_time = self._next_lesson_datetime(
                weekday,
                start_time,
                now,
            )

            candidates.append((lesson_time, lesson))

        candidates.sort(key=lambda item: item[0])

        return candidates[0][1]

    @staticmethod
    def _parse_datetime(value):
        return datetime.fromisoformat(value.replace("Z", "+00:00"))

    @staticmethod
    def _next_lesson_datetime(weekday, start_time, now):
        days_ahead = (weekday - now.isoweekday()) % 7

        hour, minute = map(int, start_time[:5].split(":"))

        lesson_date = now.date() + timedelta(days=days_ahead)

        lesson_datetime = datetime(
            lesson_date.year,
            lesson_date.month,
            lesson_date.day,
            hour,
            minute,
            tzinfo=now.tzinfo,
        )

        if lesson_datetime < now:
            lesson_datetime += timedelta(days=7)

        return lesson_datetime
