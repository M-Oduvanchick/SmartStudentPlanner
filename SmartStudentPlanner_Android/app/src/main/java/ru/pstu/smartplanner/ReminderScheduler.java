package ru.pstu.smartplanner;

import android.app.NotificationManager;
import android.content.Context;

import androidx.work.Data;
import androidx.work.OneTimeWorkRequest;
import androidx.work.WorkManager;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;

final class ReminderScheduler {
    private final Context context;
    private final Session session;

    ReminderScheduler(Context context, Session session) {
        this.context = context;
        this.session = session;
    }

    void scheduleEntries(EntriesScreen.Section section, List<PlannerEntry> entries) {
        if (!session.remindersEnabled() || section == EntriesScreen.Section.NOTES) {
            return;
        }
        List<OneTimeWorkRequest> requests = new ArrayList<>();
        for (PlannerEntry entry : entries) {
            addEntry(requests, section, entry);
        }
        replace(section.path, requests);
    }

    void replaceEntry(EntriesScreen.Section section, String id, PlannerEntry entry) {
        if (!session.remindersEnabled() || section == EntriesScreen.Section.NOTES) {
            return;
        }
        WorkManager work = WorkManager.getInstance(context);
        work.cancelAllWorkByTag(entryTag(section.path, id));
        if (entry != null) {
            List<OneTimeWorkRequest> requests = new ArrayList<>();
            addEntry(requests, section, entry);
            if (!requests.isEmpty()) {
                work.enqueue(requests);
            }
        }
    }

    private void addEntry(List<OneTimeWorkRequest> requests, EntriesScreen.Section section, PlannerEntry entry) {
        boolean task = section == EntriesScreen.Section.TASKS;
        String date = task ? entry.reminder_at : entry.deadline;
        if (!entry.is_completed && date != null) {
            add(requests, section.path, entry.id, task ? "Напоминание о задаче" : "Срок сдачи ДЗ",
                    entry.label(), OffsetDateTime.parse(date).toInstant());
        }
    }

    void scheduleLessons(Schedule schedule) {
        if (!session.remindersEnabled()) {
            return;
        }
        List<OneTimeWorkRequest> requests = new ArrayList<>();
        if (schedule != null && schedule.starts_on != null && schedule.first_week_number != null) {
            LocalDate today = LocalDate.now(PlannerActivity.PERM);
            for (int offset = 0; offset < 7; offset++) {
                LocalDate day = today.plusDays(offset);
                for (Schedule.Lesson lesson : schedule.on(day)) {
                    Instant time = day.atTime(LocalTime.parse(lesson.start_time))
                            .atZone(PlannerActivity.PERM).minusMinutes(15).toInstant();
                    add(requests, "schedule", day + "/" + lesson.id, "Скоро занятие", lesson.subject, time);
                }
            }
        }
        replace("schedule", requests);
    }

    void cancel() {
        WorkManager.getInstance(context).cancelAllWorkByTag("planner-reminders");
        context.getSystemService(NotificationManager.class).cancelAll();
    }

    private void replace(String section, List<OneTimeWorkRequest> requests) {
        WorkManager work = WorkManager.getInstance(context);
        work.cancelAllWorkByTag(sectionTag(section));
        if (!requests.isEmpty()) {
            work.enqueue(requests);
        }
    }

    private void add(List<OneTimeWorkRequest> requests, String section, String id, String title,
                     String message, Instant time) {
        long delay = Duration.between(Instant.now(), time).toMillis();
        if (delay <= 0) {
            return;
        }
        Data data = new Data.Builder()
                .putString("account", session.account())
                .putString("id", section + "/" + id)
                .putString("title", title)
                .putString("message", message)
                .putLong("time", time.toEpochMilli()).build();
        requests.add(new OneTimeWorkRequest.Builder(ReminderWorker.class)
                .setInputData(data)
                .setInitialDelay(delay, TimeUnit.MILLISECONDS)
                .addTag(sectionTag(section))
                .addTag(entryTag(section, id))
                .addTag("planner-reminders").build());
    }

    private String entryTag(String section, String id) {
        return sectionTag(section) + "/" + id;
    }

    private String sectionTag(String section) {
        return "planner-reminders/" + section;
    }
}
