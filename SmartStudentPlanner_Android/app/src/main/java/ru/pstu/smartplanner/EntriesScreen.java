package ru.pstu.smartplanner;

import android.graphics.Paint;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.PopupMenu;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.appcompat.app.AlertDialog;

import com.google.gson.JsonObject;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.time.OffsetDateTime;
import java.time.ZonedDateTime;
import java.util.List;

import static ru.pstu.smartplanner.PlannerViews.*;

final class EntriesScreen {
    enum Section {
        TASKS("tasks", "Задачи", "Добавить задачу", "Задач пока нет."),
        HOMEWORKS("homeworks", "Домашние задания", "Добавить ДЗ", "Домашних заданий пока нет."),
        NOTES("notes", "Заметки", "Добавить заметку", "Заметок пока нет.");

        final String path;
        final String title;
        final String addAction;
        final String emptyMessage;

        Section(String path, String title, String addAction, String emptyMessage) {
            this.path = path;
            this.title = title;
            this.addAction = addAction;
            this.emptyMessage = emptyMessage;
        }
    }

    private static final String[] PRIORITIES = {"low", "medium", "high"};
    private static final String[] PRIORITY_LABELS = {"Низкий", "Средний", "Высокий"};

    private final PlannerActivity activity;
    private final LinearLayout body;
    private final ApiService api = ApiClient.getApi();

    EntriesScreen(PlannerActivity activity, LinearLayout body) {
        this.activity = activity;
        this.body = body;
    }

    void load(Section section) {
        body.removeAllViews();
        LinearLayout actions = row(body);
        Button create = button(actions, section.addAction, () -> edit(section, null));
        LinearLayout.LayoutParams createLayout = new LinearLayout.LayoutParams(0, -2, 1);
        createLayout.setMarginEnd(dp(activity, 8));
        create.setLayoutParams(createLayout);
        iconButton(actions, R.drawable.ic_planner_refresh, "Обновить список", R.color.planner_accent)
                .setOnClickListener(view -> load(section));
        space(body, 12);
        activity.request(api.getEntries(activity.bearer(), section.path), entries -> render(section, entries));
    }

    private void render(Section section, List<PlannerEntry> entries) {
        activity.updateEntryReminders(section, entries);
        if (entries.isEmpty()) {
            subtle(card(body), section.emptyMessage, 16);
        }
        for (PlannerEntry entry : entries) {
            LinearLayout entryCard = card(body);
            LinearLayout header = row(entryCard);
            LinearLayout headerText = weightedColumn(header);
            TextView heading = text(headerText, entry.label(), 18, section != Section.NOTES);
            showActions(header, section, entry);
            if (section == Section.NOTES) {
                if (entry.task_id != null || entry.homework_id != null) {
                    subtle(entryCard, entry.task_id != null ? "К задаче" : "К домашнему заданию", 14);
                }
            } else {
                if (entry.is_completed) {
                    heading.setPaintFlags(heading.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
                    heading.setTextColor(color(activity, R.color.planner_muted));
                }
                boolean high = !entry.is_completed && "high".equals(entry.priority);
                int background = entry.is_completed ? R.color.planner_success_soft : R.color.planner_accent_soft;
                int foreground = entry.is_completed ? R.color.planner_success : R.color.planner_accent;
                pill(entryCard, (entry.is_completed ? "Выполнено" : "В работе")
                                + " · " + priorityLabel(entry.priority),
                        high ? R.color.planner_alert_soft : background, high ? R.color.planner_alert : foreground);
                space(entryCard, 6);
                if (entry.description != null && !entry.description.isEmpty()) {
                    text(entryCard, entry.description, 16, false);
                }
                String deadline = section == Section.TASKS ? entry.due_at : entry.deadline;
                subtle(entryCard, "Срок: " + DATE_TIME.format(inPerm(deadline)), 14);
                if (entry.reminder_at != null) {
                    subtle(entryCard, "Напоминание: " + DATE_TIME.format(inPerm(entry.reminder_at)), 14);
                }
                if (!entry.is_completed) {
                    space(entryCard, 6);
                    secondaryButton(entryCard, "Отметить выполненным", () -> complete(section, entry));
                }
            }
        }
    }

    private void showActions(LinearLayout header, Section section, PlannerEntry entry) {
        ImageButton menu = iconButton(header, R.drawable.ic_planner_more, "Действия с записью",
                R.color.planner_muted);
        menu.setOnClickListener(view -> {
            PopupMenu actions = new PopupMenu(activity, menu);
            actions.getMenu().add("Изменить").setOnMenuItemClickListener(item -> {
                edit(section, entry);
                return true;
            });
            actions.getMenu().add("Удалить").setOnMenuItemClickListener(item -> {
                confirmDelete(section, entry);
                return true;
            });
            actions.show();
        });
    }

    private void complete(Section section, PlannerEntry entry) {
        JsonObject data = new JsonObject();
        data.addProperty("is_completed", true);
        activity.request(api.updateEntry(activity.bearer(), section.path, entry.id, data), saved -> {
            activity.updateEntryReminder(section, saved.id, saved);
            load(section);
        });
    }

    private void confirmDelete(Section section, PlannerEntry entry) {
        new MaterialAlertDialogBuilder(activity).setTitle("Удалить запись?")
                .setNegativeButton("Отмена", null)
                .setPositiveButton("Удалить", (dialog, choice) ->
                        activity.request(api.deleteEntry(activity.bearer(), section.path, entry.id), result -> {
                            activity.updateEntryReminder(section, entry.id, null);
                            load(section);
                        }))
                .show();
    }

    private void edit(Section section, PlannerEntry entry) {
        LinearLayout fields = column(activity, 20);
        ScrollView scroll = new ScrollView(activity);
        scroll.addView(fields);
        AlertDialog dialog = new MaterialAlertDialogBuilder(activity)
                .setTitle(entry == null ? section.addAction : "Редактирование")
                .setView(scroll).setNegativeButton("Отмена", null).setPositiveButton("Сохранить", null)
                .create();
        if (section == Section.NOTES) {
            configureNoteForm(fields, dialog, entry);
        } else {
            configureDeadlineForm(fields, dialog, section, entry);
        }
    }

    private void configureDeadlineForm(LinearLayout fields, AlertDialog dialog, Section section,
                                       PlannerEntry entry) {
        boolean task = section == Section.TASKS;
        EditText title = field(fields, task ? "Название" : "Предмет", entry == null ? "" : entry.label(),
                200, false);
        EditText description = field(fields, "Описание", entry == null ? "" : entry.description,
                5000, true);
        DateField deadline = new DateField(fields, "Срок",
                entry == null ? null : inPerm(task ? entry.due_at : entry.deadline));
        DateField reminder = task ? new DateField(fields, "Напоминание",
                entry == null || entry.reminder_at == null ? null : inPerm(entry.reminder_at)) : null;
        if (reminder != null) {
            button(fields, "Убрать напоминание", () -> reminder.set(null));
        }
        String[] priority = {entry == null ? "medium" : entry.priority};
        Button choosePriority = secondaryButton(fields, "Приоритет: " + priorityLabel(priority[0]), () -> {});
        choosePriority.setOnClickListener(view -> new MaterialAlertDialogBuilder(activity).setTitle("Приоритет")
                .setItems(PRIORITY_LABELS, (picker, index) -> {
                    priority[0] = PRIORITIES[index];
                    choosePriority.setText("Приоритет: " + PRIORITY_LABELS[index]);
                }).show());

        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String name = title.getText().toString().trim();
            String detail = description.getText().toString().trim();
            if (name.isEmpty()) {
                title.setError(task ? "Введите название." : "Укажите предмет.");
                return;
            }
            if (!task && detail.isEmpty()) {
                description.setError("Введите описание.");
                return;
            }
            if (deadline.value == null) {
                activity.showError("Выберите дату и время срока.");
                return;
            }
            if (!task && deadline.value.isBefore(entry == null
                    ? ZonedDateTime.now(PlannerActivity.PERM).withSecond(0).withNano(0)
                    : inPerm(entry.created_at)) && (entry == null
                    || !deadline.value.isEqual(inPerm(entry.deadline)))) {
                activity.showError("Срок ДЗ должен быть позже даты создания.");
                return;
            }
            JsonObject data = new JsonObject();
            data.addProperty(task ? "title" : "subject", name);
            data.addProperty("description", detail.isEmpty() ? null : detail);
            data.addProperty(task ? "due_at" : "deadline", deadline.iso());
            data.addProperty("priority", priority[0]);
            if (reminder != null) {
                data.addProperty("reminder_at", reminder.iso());
            }
            save(section, entry, data, dialog);
        });
    }

    private void configureNoteForm(LinearLayout fields, AlertDialog dialog, PlannerEntry entry) {
        EditText content = field(fields, "Текст заметки", entry == null ? "" : entry.content, 10000, true);
        JsonObject links = new JsonObject();
        links.addProperty("task_id", entry == null ? null : entry.task_id);
        links.addProperty("homework_id", entry == null ? null : entry.homework_id);
        String existing = entry == null || entry.task_id == null && entry.homework_id == null
                ? "Без привязки" : entry.task_id != null ? "К задаче" : "К домашнему заданию";
        TextView link = text(fields, existing, 15, false);
        secondaryButton(fields, "Связать с задачей", () -> pickLink(Section.TASKS, links, link, dialog));
        secondaryButton(fields, "Связать с ДЗ", () -> pickLink(Section.HOMEWORKS, links, link, dialog));
        secondaryButton(fields, "Убрать привязку", () -> {
            links.addProperty("task_id", (String) null);
            links.addProperty("homework_id", (String) null);
            link.setText("Без привязки");
        });
        dialog.show();
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(view -> {
            String value = content.getText().toString().trim();
            if (value.isEmpty()) {
                content.setError("Введите текст заметки.");
                return;
            }
            JsonObject data = links.deepCopy();
            data.addProperty("content", value);
            save(Section.NOTES, entry, data, dialog);
        });
    }

    private void pickLink(Section section, JsonObject links, TextView link, AlertDialog editor) {
        activity.request(api.getEntries(activity.bearer(), section.path), choices -> {
            if (!editor.isShowing()) {
                return;
            }
            if (choices.isEmpty()) {
                activity.showError(section.emptyMessage);
                return;
            }
            String[] labels = choices.stream().map(PlannerEntry::label).toArray(String[]::new);
            new MaterialAlertDialogBuilder(activity).setTitle(section.title)
                    .setItems(labels, (picker, index) -> {
                        PlannerEntry selected = choices.get(index);
                        links.addProperty("task_id", section == Section.TASKS ? selected.id : null);
                        links.addProperty("homework_id", section == Section.HOMEWORKS ? selected.id : null);
                        link.setText("Связано: " + selected.label());
                    }).setNegativeButton("Отмена", null).show();
        });
    }

    private void save(Section section, PlannerEntry entry, JsonObject data, AlertDialog dialog) {
        activity.request(entry == null
                ? api.createEntry(activity.bearer(), section.path, data)
                : api.updateEntry(activity.bearer(), section.path, entry.id, data), saved -> {
                    activity.updateEntryReminder(section, saved.id, saved);
                    dialog.dismiss();
                    load(section);
                }, code -> {
                    if (code == 422 && section == Section.HOMEWORKS) {
                        activity.showError("Проверьте описание, предмет и срок сдачи.");
                        return true;
                    }
                    return false;
                });
    }

    private static ZonedDateTime inPerm(String date) {
        return OffsetDateTime.parse(date).atZoneSameInstant(PlannerActivity.PERM);
    }

    private static String priorityLabel(String priority) {
        for (int index = 0; index < PRIORITIES.length; index++) {
            if (PRIORITIES[index].equals(priority)) {
                return PRIORITY_LABELS[index];
            }
        }
        return PRIORITY_LABELS[1];
    }

    private final class DateField {
        private final String label;
        private final Button pick;
        private ZonedDateTime value;

        DateField(LinearLayout fields, String label, ZonedDateTime initial) {
            this.label = label;
            pick = secondaryButton(fields, "", () -> pickDateTime(activity,
                    value == null ? ZonedDateTime.now(PlannerActivity.PERM) : value, this::set));
            set(initial);
        }

        void set(ZonedDateTime date) {
            value = date;
            pick.setText(label + ": " + (date == null ? "Выбрать" : DATE_TIME.format(date)));
        }

        String iso() {
            return value == null ? null : value.toOffsetDateTime().toString();
        }
    }
}
