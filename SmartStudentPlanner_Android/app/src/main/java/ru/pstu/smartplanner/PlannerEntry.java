package ru.pstu.smartplanner;

import androidx.annotation.Keep;

@Keep
final class PlannerEntry {
    String id;
    String title;
    String subject;
    String description;
    String due_at;
    String deadline;
    String reminder_at;
    String priority;
    String created_at;
    boolean is_completed;
    String content;
    String task_id;
    String homework_id;

    String label() {
        if (title != null) {
            return title;
        }
        return subject != null ? subject : content;
    }
}
