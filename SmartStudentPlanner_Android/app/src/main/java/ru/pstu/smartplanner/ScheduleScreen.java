package ru.pstu.smartplanner;

import android.widget.EditText;
import android.widget.LinearLayout;

import androidx.appcompat.app.AlertDialog;

import com.google.gson.JsonObject;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

import static ru.pstu.smartplanner.PlannerViews.*;

final class ScheduleScreen {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("HH:mm");

    private final PlannerActivity activity;
    private final LinearLayout body;
    private final ApiService api = ApiClient.getApi();
    private LocalDate day;
    private Schedule schedule;

    ScheduleScreen(PlannerActivity activity, LinearLayout body, LocalDate day) {
        this.activity = activity;
        this.body = body;
        this.day = day;
    }

    LocalDate day() {
        return day;
    }

    void load() {
        body.removeAllViews();
        button(body, "Загрузить расписание", this::load);
        activity.request(api.getSchedule(activity.bearer()), this::show, code -> {
            if (code == 404) {
                show(null);
                return true;
            }
            return false;
        });
    }

    private void show(Schedule loaded) {
        schedule = loaded;
        activity.updateLessonReminders(loaded);
        render();
    }

    private void render() {
        body.removeAllViews();
        if (schedule == null) {
            text(body, "Выберите учебную группу ПНИПУ, чтобы увидеть пары.", 17, false);
            button(body, "Выбрать группу", this::chooseGroup);
            return;
        }

        text(body, schedule.group.name, 23, true);
        LinearLayout groupActions = row(body);
        rowButton(groupActions, "Сменить группу", this::chooseGroup);
        rowButton(groupActions, "Обновить расписание", () ->
                activity.request(api.refreshSchedule(activity.bearer()), this::show));

        text(body, DAY.format(day) + " " + day.getYear(), 19, true);
        LinearLayout dayActions = row(body);
        rowButton(dayActions, "Назад", () -> selectDay(day.minusDays(1)));
        rowButton(dayActions, "Сегодня", () -> selectDay(LocalDate.now(PlannerActivity.PERM)));
        rowButton(dayActions, "Дальше", () -> selectDay(day.plusDays(1)));
        button(body, "Выбрать дату", () -> pickDay(activity, day, this::selectDay));

        List<Schedule.Lesson> lessons = schedule.on(day);
        if (lessons.isEmpty()) {
            text(body, "На этот день занятий нет.", 16, false);
        }
        for (Schedule.Lesson lesson : lessons) {
            text(body, LocalTime.parse(lesson.start_time).format(TIME) + "–"
                    + LocalTime.parse(lesson.end_time).format(TIME) + "  " + lesson.subject, 18, true);
            detail("Преподаватель", lesson.teacher);
            detail("Аудитория", lesson.room);
            detail("Корпус", lesson.building);
            if (lesson.subgroup != null) {
                detail("Подгруппа", lesson.subgroup.toString());
            }
            if (schedule.starts_on == null || schedule.first_week_number == null) {
                if ("odd".equals(lesson.week_pattern)) {
                    text(body, "Нечётная неделя", 14, false);
                } else if ("even".equals(lesson.week_pattern)) {
                    text(body, "Чётная неделя", 14, false);
                }
            }
        }
    }

    private void detail(String label, String value) {
        if (value != null && !value.trim().isEmpty()) {
            text(body, label + ": " + value, 15, false);
        }
    }

    private void selectDay(LocalDate date) {
        day = date;
        render();
    }

    private void chooseGroup() {
        LinearLayout content = column(activity, 20);
        EditText group = field(content, "Название группы", "", 100, false);
        AlertDialog dialog = new AlertDialog.Builder(activity).setTitle("Учебная группа")
                .setView(content).setNegativeButton("Отмена", null)
                .setPositiveButton("Найти", null).create();
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = group.getText().toString().trim();
            if (name.length() < 2) {
                group.setError("Введите название группы.");
                return;
            }
            activity.request(api.findSchedule(activity.bearer(), name), documents -> {
                if (documents.isEmpty()) {
                    if (dialog.isShowing()) {
                        group.setError("Расписание для этой группы не найдено.");
                    }
                } else if (dialog.isShowing()) {
                    chooseDocument(name, documents, dialog);
                }
            });
        });
    }

    private void chooseDocument(String group, List<Schedule.Document> documents, AlertDialog search) {
        String[] titles = documents.stream().map(document -> document.title == null
                || document.title.isEmpty() ? document.filename : document.title + "\n" + document.filename)
                .toArray(String[]::new);
        new AlertDialog.Builder(activity).setTitle("Выберите расписание")
                .setItems(titles, (dialog, index) -> {
                    JsonObject data = new JsonObject();
                    data.addProperty("group_name", group);
                    data.addProperty("document_url", documents.get(index).url);
                    activity.request(api.importSchedule(activity.bearer(), data), selected -> {
                        search.dismiss();
                        day = LocalDate.now(PlannerActivity.PERM);
                        show(selected);
                    });
                })
                .setNegativeButton("Назад", null).show();
    }
}
