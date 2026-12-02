import argparse
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from io import BytesIO
from pathlib import Path
from urllib.parse import urlsplit

from openpyxl import Workbook

MODE_FILE = Path("/tmp/demo-schedule-mode")
WEEKDAYS = ("понедельник", "вторник", "среда", "четверг", "пятница", "суббота", "воскресенье")


def build_workbook(subject: str) -> bytes:
    workbook = Workbook()
    sheet = workbook.active
    sheet.title = "Расписание"
    sheet.merge_cells("A1:D1")
    sheet["A1"] = "Осенний семестр 2026-2027 уч. года"
    sheet.merge_cells("A2:D2")
    sheet["A2"] = "Начало занятий с 1 сентября - 1 неделя"
    sheet["A3"] = "Дни"
    sheet["B3"] = "Время"
    sheet.merge_cells("C3:D3")
    sheet["C3"] = "ИВТ-25-1б"

    for index, weekday in enumerate(WEEKDAYS):
        first = 4 + 2 * index
        last = first + 1
        sheet.merge_cells(f"A{first}:A{last}")
        sheet.merge_cells(f"B{first}:B{last}")
        sheet.merge_cells(f"C{first}:D{last}")
        sheet[f"A{first}"] = weekday
        sheet[f"B{first}"] = "8:00"
        sheet[f"C{first}"] = f"{subject} (лек)\nдоц. Петров А.А. 402 к.А (ЭТФ)"

    data = BytesIO()
    workbook.save(data)
    workbook.close()
    return data.getvalue()


class ScheduleHandler(BaseHTTPRequestHandler):
    workbooks: dict[str, bytes]

    def do_GET(self) -> None:
        path = urlsplit(self.path).path
        if path == "/health":
            self.send_body(b"ok", "text/plain")
        elif path == "/student/schedule/":
            self.send_body(
                '<a href="/upload/schedule.xlsx">До смены</a>'.encode(),
                "text/html; charset=utf-8",
            )
        elif path == "/upload/schedule.xlsx":
            mode = MODE_FILE.read_text().strip() if MODE_FILE.exists() else "original"
            if mode == "unavailable":
                self.send_error(503)
                return
            self.send_body(
                self.workbooks.get(mode, self.workbooks["original"]),
                "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet",
            )
        else:
            self.send_error(404)

    def send_body(self, content: bytes, content_type: str) -> None:
        self.send_response(200)
        self.send_header("Content-Type", content_type)
        self.send_header("Content-Length", str(len(content)))
        self.end_headers()
        self.wfile.write(content)


if __name__ == "__main__":
    parser = argparse.ArgumentParser()
    parser.add_argument("mode", nargs="?", choices=("original", "changed", "unavailable"))
    mode = parser.parse_args().mode
    if mode:
        next_mode_file = MODE_FILE.with_suffix(".next")
        next_mode_file.write_text(mode, encoding="ascii")
        next_mode_file.replace(MODE_FILE)
    else:
        ScheduleHandler.workbooks = {
            "original": build_workbook("БАЗЫ ДАННЫХ"),
            "changed": build_workbook("ДИСКРЕТНАЯ МАТЕМАТИКА"),
        }
        ThreadingHTTPServer(("0.0.0.0", 8080), ScheduleHandler).serve_forever()
