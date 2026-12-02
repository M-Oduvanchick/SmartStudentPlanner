import io
import unittest
from contextlib import redirect_stderr, redirect_stdout
from datetime import datetime
from unittest.mock import patch
from zoneinfo import ZoneInfo

import httpx

from linux.app.main import main


class LinuxClientTest(unittest.TestCase):
    def run_client(self, responses, expected_exit):
        calls = []

        def backend(request):
            path = request.url.path
            calls.append(path)
            if path not in ("/health", "/api/v1/auth/login"):
                self.assertEqual(request.headers["Authorization"], "Bearer test")
            status, body = responses[path]
            return httpx.Response(status, json=body)

        output, errors = io.StringIO(), io.StringIO()
        with (
            httpx.Client(transport=httpx.MockTransport(backend)) as http,
            patch("linux.app.api_client.httpx.get", side_effect=lambda url, **kw: http.get(url, headers=kw.get("headers"))),
            patch("linux.app.api_client.httpx.post", side_effect=lambda url, **kw: http.post(url, json=kw["json"])),
            patch("linux.app.main.datetime", wraps=datetime) as clock,
            patch("sys.argv", ["planner"]),
            redirect_stdout(output),
            redirect_stderr(errors),
        ):
            clock.now.return_value = datetime(2026, 12, 2, 10, tzinfo=ZoneInfo("Asia/Yekaterinburg"))
            self.assertEqual(main(), expected_exit)
        return output.getvalue(), errors.getvalue(), calls

    def test_summary_uses_perms_date_and_schedule_week(self):
        lesson = {"weekday": 3, "start_time": "11:00:00", "end_time": "12:30:00"}
        responses = {
            "/health": (200, {"status": "ok"}),
            "/api/v1/auth/login": (200, {"access_token": "test"}),
            "/api/v1/users/me": (200, {"username": "student"}),
            "/api/v1/tasks": (200, [
                {"title": "Later", "due_at": "2026-12-03T06:00:00Z", "is_completed": False},
                {"title": "Completed", "due_at": "2026-12-02T06:00:00Z", "is_completed": True},
            ]),
            "/api/v1/homeworks": (200, [
                {"subject": "Overdue", "deadline": "2026-12-01T06:00:00Z", "is_completed": False},
                {"subject": "Homework", "deadline": "2026-12-02T17:00:00Z", "is_completed": False},
            ]),
            "/api/v1/schedule": (200, {
                "starts_on": "2026-11-25",
                "first_week_number": 1,
                "lessons": [{**lesson, "subject": "Odd", "week_pattern": "odd"},
                            {**lesson, "subject": "Even", "week_pattern": "even"}],
            }),
        }
        output, errors, calls = self.run_client(responses, 0)
        self.assertEqual(errors, "")
        self.assertEqual(calls.count("/api/v1/tasks"), 1)
        self.assertIn("Активных задач: 1", output)
        self.assertIn("Homework — 02.12.2026 22:00", output)
        self.assertIn("Even — 02.12.2026 11:00", output)
        for pin in range(4):
            self.assertIn(f"Пин {pin} -> ON", output)

    def test_empty_account(self):
        output, errors, _ = self.run_client({
            "/health": (200, {}),
            "/api/v1/auth/login": (200, {"access_token": "test"}),
            "/api/v1/users/me": (200, {"username": "student"}),
            "/api/v1/tasks": (200, []),
            "/api/v1/homeworks": (200, []),
            "/api/v1/schedule": (404, {"detail": "Schedule is not selected"}),
        }, 0)
        self.assertEqual(errors, "")
        self.assertIn("Активных задач: 0", output)
        for pin in range(4):
            self.assertIn(f"Пин {pin} -> OFF", output)

    def test_invalid_credentials_produce_a_readable_error(self):
        _, errors, calls = self.run_client({
            "/health": (200, {}),
            "/api/v1/auth/login": (401, {}),
        }, 1)
        self.assertIn("Ошибка авторизации", errors)
        self.assertEqual(calls, ["/health", "/api/v1/auth/login"])
