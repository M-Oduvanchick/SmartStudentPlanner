import os
import sys
from datetime import datetime

import httpx

from .api_client import APIClient
from .planner import Planner
from .gpio.virtual_gpio import VirtualGPIO


def main():
    try:
        _run()
    except httpx.RequestError as error:
        print(
            f"Ошибка соединения с backend: {error}",
            file=sys.stderr,
        )
        print(
            "Проверьте, что backend запущен и доступен по PLANNER_API_URL",
            file=sys.stderr,
        )
        sys.exit(1)


def _run():
    base_url = os.getenv("PLANNER_API_URL", "http://localhost:8000")
    login = os.getenv("PLANNER_LOGIN", "student")
    password = os.getenv("PLANNER_PASSWORD", "secure-password")

    client = APIClient(base_url)

    print("=== Smart Student Planner (Linux / Khadas demo) ===")
    print()

    print("Проверка backend:")
    print(client.health_check())
    print()

    print("Авторизация:")
    client.login(login, password)
    print("Авторизация успешна")
    print()

    print("Текущий пользователь:")
    print(client.get_current_user())
    print()

    planner = Planner(client)
    gpio = VirtualGPIO(pin_count=4)

    print("=== Учебная информация ===")

    active_tasks = planner.get_active_tasks_count()
    print(f"Активных задач: {active_tasks}")
    gpio.set_pin(0, active_tasks > 0)

    nearest_deadline = planner.get_nearest_deadline()
    if nearest_deadline:
        kind = "ДЗ" if nearest_deadline["kind"] == "homework" else "задача"
        print(
            f"Ближайший дедлайн ({kind}): "
            f"{nearest_deadline['title']} ({nearest_deadline['due_at']})"
        )
        deadline_dt = datetime.fromisoformat(
            str(nearest_deadline["due_at"]).replace("Z", "+00:00")
        )
        gpio.set_pin(1, deadline_dt.date() == datetime.now().astimezone().date())
    else:
        print("Ближайших дедлайнов нет")
        gpio.set_pin(1, False)

    nearest_lesson = planner.get_nearest_lesson()
    if nearest_lesson:
        print(
            "Ближайшая пара: "
            f"{nearest_lesson['subject']} "
            f"({nearest_lesson['start_time']}–{nearest_lesson['end_time']})"
        )
        if nearest_lesson.get("room"):
            print(f"Аудитория: {nearest_lesson['room']}")
        if nearest_lesson.get("building"):
            print(f"Корпус: {nearest_lesson['building']}")
        today = datetime.now().astimezone().isoweekday()
        gpio.set_pin(2, nearest_lesson["weekday"] == today)
    else:
        print("Расписание не найдено")
        gpio.set_pin(2, False)

    gpio.set_pin(3, active_tasks > 0 and nearest_deadline is not None)

    print()
    print("=== Индикация GPIO ===")
    print("Пин 0: есть активные задачи")
    print("Пин 1: дедлайн сегодня")
    print("Пин 2: пара сегодня")
    print("Пин 3: есть задачи и дедлайн одновременно")

    gpio.cleanup()


if __name__ == "__main__":
    main()
