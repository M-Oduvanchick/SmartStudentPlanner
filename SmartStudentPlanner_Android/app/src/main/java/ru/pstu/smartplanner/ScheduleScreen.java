package ru.pstu.smartplanner;

import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.gson.JsonObject;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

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
        secondaryButton(body, "Загрузить расписание", this::load);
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
            LinearLayout empty = card(body);
            text(empty, "Учебная группа", 21, true);
            subtle(empty, "Выберите группу ПНИПУ, чтобы увидеть расписание.", 15);
            space(empty, 10);
            button(empty, "Выбрать группу", this::chooseGroup);
            return;
        }

        renderGroup();
        renderDate();

        List<Schedule.Lesson> lessons = schedule.on(day);
        if (lessons.isEmpty()) {
            subtle(card(body), "На этот день занятий нет.", 16);
        }
        for (Schedule.Lesson lesson : lessons) {
            LinearLayout lessonCard = card(body);
            pill(lessonCard, LocalTime.parse(lesson.start_time).format(TIME) + "–"
                            + LocalTime.parse(lesson.end_time).format(TIME),
                    R.color.planner_accent_soft, R.color.planner_accent);
            space(lessonCard, 6);
            text(lessonCard, lesson.subject, 19, true);
            detail(lessonCard, "Преподаватель", lesson.teacher);
            detail(lessonCard, "Аудитория", lesson.room);
            detail(lessonCard, "Корпус", lesson.building);
            if (lesson.subgroup != null) {
                detail(lessonCard, "Подгруппа", lesson.subgroup.toString());
            }
            if (schedule.starts_on == null || schedule.first_week_number == null) {
                if ("odd".equals(lesson.week_pattern)) {
                    subtle(lessonCard, "Нечётная неделя", 14);
                } else if ("even".equals(lesson.week_pattern)) {
                    subtle(lessonCard, "Чётная неделя", 14);
                }
            }
        }
    }

    private void renderGroup() {
        LinearLayout group = row(card(body));
        LinearLayout details = weightedColumn(group);
        subtle(details, "Учебная группа", 13);
        text(details, schedule.group.name, 20, true);
        ImageButton menu = iconButton(group, R.drawable.ic_planner_more, "Действия с расписанием",
                R.color.planner_muted);
        menu.setOnClickListener(view -> {
            PopupMenu actions = new PopupMenu(activity, menu);
            actions.getMenu().add("Сменить группу").setOnMenuItemClickListener(item -> {
                chooseGroup();
                return true;
            });
            actions.getMenu().add("Обновить расписание").setOnMenuItemClickListener(item -> {
                activity.request(api.refreshSchedule(activity.bearer()), this::show);
                return true;
            });
            actions.show();
        });
    }

    private void renderDate() {
        LinearLayout date = card(body);
        date.setBackground(background(activity, R.color.planner_accent_soft, 22));
        date.setPadding(dp(activity, 4), dp(activity, 10), dp(activity, 4), dp(activity, 10));
        LinearLayout controls = row(date);
        iconButton(controls, R.drawable.ic_planner_previous, "Предыдущий день", R.color.planner_accent)
                .setOnClickListener(view -> selectDay(day.minusDays(1)));
        LinearLayout center = weightedColumn(controls);
        TextView selected = text(center, DAY.format(day), 17, true);
        selected.setGravity(Gravity.CENTER);
        TextView choose = subtle(center, "Выбрать дату", 13);
        choose.setTextColor(color(activity, R.color.planner_accent));
        choose.setGravity(Gravity.CENTER);
        center.setMinimumHeight(dp(activity, 48));
        center.setGravity(Gravity.CENTER);
        center.setOnClickListener(view -> pickDay(activity, day, this::selectDay));
        iconButton(controls, R.drawable.ic_planner_next, "Следующий день", R.color.planner_accent)
                .setOnClickListener(view -> selectDay(day.plusDays(1)));
        if (!day.equals(LocalDate.now(PlannerActivity.PERM))) {
            secondaryButton(date, "Сегодня", () -> selectDay(LocalDate.now(PlannerActivity.PERM)));
        }
    }

    private void detail(LinearLayout card, String label, String value) {
        if (value != null && !value.trim().isEmpty()) {
            subtle(card, label + ": " + value, 14);
        }
    }

    private void selectDay(LocalDate date) {
        day = date;
        render();
    }

    private void chooseGroup() {
        LinearLayout content = column(activity, 20);
        EditText group = field(content, "Название группы", "", 100, false);
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity).setTitle("Учебная группа")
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
        new MaterialAlertDialogBuilder(activity).setTitle("Выберите расписание")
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
