import argparse
import os
import sys
from datetime import datetime
from time import sleep
from zoneinfo import ZoneInfo

import httpx

from .api_client import APIClient
from .gpio.virtual_gpio import VirtualGPIO
from .planner import Planner


def show_summary(planner, gpio, now):
    active_tasks, deadline, lesson = planner.get_summary(now)
    print(f"Активных задач: {active_tasks}")
    if deadline:
        due, title, kind = deadline
        label = "ДЗ" if kind == "homework" else "задача"
        print(f"Ближайший дедлайн ({label}): {title} — {due:%d.%m.%Y %H:%M}")
    else:
        print("Предстоящих дедлайнов нет")
    if lesson:
        starts_at, details = lesson
        print(f"Ближайшая пара: {details['subject']} — {starts_at:%d.%m.%Y %H:%M}–{details['end_time'][:5]}")
        for key, label in (("teacher", "Преподаватель"), ("room", "Аудитория"), ("building", "Корпус")):
            if details.get(key):
                print(f"{label}: {details[key]}")
    else:
        print("Предстоящих занятий нет. Расписание можно выбрать в Android.")

    gpio.set_pin(0, active_tasks > 0)
    gpio.set_pin(1, bool(deadline and deadline[0].date() == now.date()))
    gpio.set_pin(2, bool(lesson and lesson[0].date() == now.date()))
    gpio.set_pin(3, active_tasks > 0 and deadline is not None)
    print(flush=True)


def main():
    parser = argparse.ArgumentParser(description="Smart Student Planner для Linux")
    parser.add_argument("--interval", type=int, default=0, help="Обновлять сводку через N секунд")
    args = parser.parse_args()
    if args.interval < 0:
        parser.error("--interval должен быть неотрицательным")

    timezone = ZoneInfo("Asia/Yekaterinburg")
    client = APIClient(os.getenv("PLANNER_API_URL", "http://localhost:8000"))
    login = os.getenv("PLANNER_LOGIN", "student")
    password = os.getenv("PLANNER_PASSWORD", "secure-password")
    gpio = None
    try:
        client.health_check()
        client.login(login, password)
        user = client.get_current_user()
        print(f"=== Smart Student Planner (Linux) | {user['username']} ===")
        planner = Planner(client)
        gpio = VirtualGPIO(pin_count=4)
        while True:
            try:
                show_summary(planner, gpio, datetime.now(timezone))
            except httpx.HTTPStatusError as error:
                if not args.interval or error.response.status_code != 401:
                    raise
                client.login(login, password)
                show_summary(planner, gpio, datetime.now(timezone))
            if not args.interval:
                return 0
            sleep(args.interval)
    except KeyboardInterrupt:
        return 0
    except httpx.HTTPStatusError as error:
        if error.response.status_code == 401:
            print("Ошибка авторизации. Проверьте PLANNER_LOGIN и PLANNER_PASSWORD.", file=sys.stderr)
        else:
            print(f"Backend вернул HTTP {error.response.status_code} для {error.request.url.path}.", file=sys.stderr)
        return 1
    except httpx.RequestError as error:
        print(f"Backend недоступен: {error.request.url}. Проверьте PLANNER_API_URL.", file=sys.stderr)
        return 1
    finally:
        if gpio is not None:
            gpio.cleanup()


if __name__ == "__main__":
    sys.exit(main())
