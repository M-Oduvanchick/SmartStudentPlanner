from datetime import date, datetime, time, timedelta

import httpx


class Planner:
    def __init__(self, api_client):
        self.api_client = api_client

    def get_summary(self, now):
        tasks = [task for task in self.api_client.get_tasks() if not task["is_completed"]]
        homeworks = [hw for hw in self.api_client.get_homeworks() if not hw["is_completed"]]
        deadlines = []
        for entries, title_key, time_key, kind in (
            (tasks, "title", "due_at", "task"),
            (homeworks, "subject", "deadline", "homework"),
        ):
            for entry in entries:
                if entry.get(time_key):
                    due = datetime.fromisoformat(entry[time_key].replace("Z", "+00:00")).astimezone(now.tzinfo)
                    if due >= now:
                        deadlines.append((due, entry[title_key], kind))
        return len(tasks), min(deadlines, default=None), self.get_nearest_lesson(now)

    def get_nearest_lesson(self, now):
        try:
            schedule = self.api_client.get_schedule()
        except httpx.HTTPStatusError as error:
            if error.response.status_code == 404:
                return None
            raise

        starts_on = schedule.get("starts_on")
        start = date.fromisoformat(starts_on) if starts_on else None
        first_week = schedule.get("first_week_number")
        first_day = max(now.date(), start) if start else now.date()
        slots = {}
        for lesson in schedule["lessons"]:
            slots.setdefault(lesson["weekday"], []).append(lesson)

        # Every supported pattern repeats within two weeks, even when today's
        # matching slot has already started.
        for offset in range(15):
            day = first_day + timedelta(days=offset)
            week_pattern = None
            if start and first_week is not None:
                weeks_since_start = ((day - start).days + start.weekday()) // 7
                week_pattern = "odd" if (first_week + weeks_since_start) % 2 else "even"
            candidates = []
            for lesson in slots.get(day.isoweekday(), ()):
                if week_pattern and lesson["week_pattern"] not in ("every", week_pattern):
                    continue
                starts_at = datetime.combine(day, time.fromisoformat(lesson["start_time"]), now.tzinfo)
                if starts_at >= now:
                    candidates.append((starts_at, lesson))
            if candidates:
                return min(candidates, key=lambda candidate: candidate[0])
        return None
