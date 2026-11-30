import argparse
import json
import os
import subprocess
from collections.abc import Callable
from datetime import UTC, datetime, timedelta
from time import monotonic, sleep
from urllib.error import HTTPError
from urllib.parse import urlencode
from urllib.request import Request, urlopen
from uuid import uuid4

GROUP_NAME = "ИВТ-25-1б"
ORIGINAL_SUBJECT = "БАЗЫ ДАННЫХ"
CHANGED_SUBJECT = "ДИСКРЕТНАЯ МАТЕМАТИКА"


def wait_for(description: str, condition: Callable[[], bool]) -> None:
    deadline = monotonic() + 60
    while monotonic() < deadline:
        if condition():
            return
        sleep(1)
    raise RuntimeError(f"Timed out waiting for {description}")


def main() -> None:
    parser = argparse.ArgumentParser()
    parser.add_argument("--api-url", default="http://127.0.0.1:8000")
    parser.add_argument("--release-sha")
    parser.add_argument("--check-refresh", action="store_true")
    args = parser.parse_args()
    compose = (
        ["bash", "deploy/run-dev.sh", args.release_sha]
        if args.release_sha
        else ["docker", "compose", "-f", "compose.yaml", "-f", "deploy/compose.demo.yaml"]
    )
    token = None

    def request(path: str, *, method: str = "GET", payload: dict | None = None):
        headers = {"Content-Type": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        req = Request(
            args.api_url.rstrip("/") + path,
            data=json.dumps(payload).encode() if payload is not None else None,
            headers=headers,
            method=method,
        )
        try:
            with urlopen(req, timeout=10) as response:
                return json.load(response)
        except HTTPError as error:
            raise RuntimeError(f"{method} {path}: HTTP {error.code}") from error

    def set_mode(mode: str) -> None:
        subprocess.run(
            [*compose, "exec", "-T", "schedule-source", "python", "/demo/schedule_source.py", mode],
            check=True,
        )

    request("/health")
    set_mode("original")
    login = f"smoke_{uuid4().hex}"
    password = uuid4().hex
    request(
        "/api/v1/auth/register",
        method="POST",
        payload={"username": login, "email": f"{login}@example.org", "password": password},
    )
    session = request(
        "/api/v1/auth/login", method="POST", payload={"identifier": login, "password": password}
    )
    token = session["access_token"]
    query = urlencode({"group_name": GROUP_NAME})
    documents = request(f"/api/v1/schedule/documents?{query}")
    request(
        "/api/v1/schedule/import",
        method="POST",
        payload={"group_name": GROUP_NAME, "document_url": documents[0]["url"]},
    )

    now = datetime.now(UTC)
    due_at = (now + timedelta(days=2)).isoformat()
    task = request(
        "/api/v1/tasks", method="POST", payload={"title": "Smoke done", "due_at": due_at}
    )
    request("/api/v1/tasks", method="POST", payload={"title": "Smoke pending", "due_at": due_at})
    request(f"/api/v1/tasks/{task['id']}", method="PATCH", payload={"is_completed": True})
    request(
        "/api/v1/homeworks",
        method="POST",
        payload={
            "subject": "Smoke homework",
            "description": "CI fixture",
            "deadline": (now + timedelta(days=1)).isoformat(),
        },
    )

    linux = subprocess.run(
        [*compose, "run", "--rm", "-T", "-e", "PLANNER_LOGIN", "-e", "PLANNER_PASSWORD", "linux"],
        env={**os.environ, "PLANNER_LOGIN": login, "PLANNER_PASSWORD": password},
        capture_output=True,
        encoding="utf-8",
        check=False,
    )
    if linux.returncode:
        raise RuntimeError(f"Linux client exited with code {linux.returncode}: {linux.stderr}")
    for expected in ("Активных задач: 1", "Smoke homework", ORIGINAL_SUBJECT, "[VirtualGPIO]"):
        if expected not in linux.stdout:
            raise RuntimeError(f"Linux client did not report {expected!r}")

    if args.check_refresh:
        try:
            set_mode("changed")

            def shows_changed_schedule() -> bool:
                schedule = request("/api/v1/schedule")
                return bool(schedule["lessons"]) and all(
                    lesson["subject"] == CHANGED_SUBJECT for lesson in schedule["lessons"]
                )

            wait_for("new XLSX contents", shows_changed_schedule)
            failure_start = datetime.now(UTC).isoformat()
            set_mode("unavailable")

            def logged_failed_refresh() -> bool:
                logs = subprocess.run(
                    [*compose, "logs", "--no-color", "--since", failure_start, "schedule-refresh"],
                    capture_output=True,
                    text=True,
                    check=True,
                )
                return "Cannot refresh PNRPU schedule file" in logs.stdout + logs.stderr

            wait_for("a failed XLSX refresh", logged_failed_refresh)
            if not shows_changed_schedule():
                raise RuntimeError("The last valid schedule was lost after the source error")
        finally:
            set_mode("original")

    print("Backend, PostgreSQL and Linux smoke checks passed.")


if __name__ == "__main__":
    main()
