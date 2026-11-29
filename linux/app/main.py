from .api_client import APIClient
from .planner import Planner


def main():
    client = APIClient("http://localhost:8000")

    print("=== Smart Student Planner ===")
    print()

    print("Проверка backend:")
    print(client.health_check())
    print()

    print("Авторизация:")
    client.login("student", "secure-password")
    print("Авторизация успешна")
    print()

    print("Текущий пользователь:")
    print(client.get_current_user())
    print()

    planner = Planner(client)

    print("=== Учебная информация ===")

    active_tasks = planner.get_active_tasks_count()
    print(f"Активных задач: {active_tasks}")

    nearest_deadline = planner.get_nearest_deadline()

    if nearest_deadline:
        print(
            "Ближайший дедлайн: "
            f"{nearest_deadline['title']} "
            f"({nearest_deadline['due_at']})"
        )
    else:
        print("Ближайших дедлайнов нет")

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
    else:
        print("Расписание не найдено")


if __name__ == "__main__":
    main()
