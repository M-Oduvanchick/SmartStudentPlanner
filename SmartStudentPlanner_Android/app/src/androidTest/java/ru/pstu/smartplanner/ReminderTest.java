package ru.pstu.smartplanner;

import android.app.NotificationManager;
import android.content.Context;
import android.os.SystemClock;
import android.service.notification.StatusBarNotification;

import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.OffsetDateTime;
import java.util.Collections;
import java.util.UUID;

import static org.junit.Assert.fail;
import static org.junit.Assume.assumeTrue;

@RunWith(AndroidJUnit4.class)
public class ReminderTest {
    @Test
    public void enabledTaskReminderPostsAnAndroidNotification() {
        // The smoke suite uses a dedicated test device and application installation.
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("plannerSmokeFixture")));
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        assumeTrue(ReminderWorker.hasPermission(app));

        Session session = new Session(app);
        ReminderScheduler reminders = new ReminderScheduler(app, session);
        PlannerEntry task = new PlannerEntry();
        task.id = UUID.randomUUID().toString();
        task.title = "Проверка напоминания";
        task.reminder_at = OffsetDateTime.now().plusSeconds(3).toString();
        NotificationManager notifications = app.getSystemService(NotificationManager.class);

        session.save("reminder-smoke-session");
        session.saveAccount("reminder-smoke-account");
        session.setRemindersEnabled(true);
        try {
            reminders.scheduleEntries(EntriesScreen.Section.TASKS, Collections.singletonList(task));
            long deadline = SystemClock.uptimeMillis() + 45_000;
            while (SystemClock.uptimeMillis() < deadline) {
                for (StatusBarNotification notification : notifications.getActiveNotifications()) {
                    if (("tasks/" + task.id).equals(notification.getTag())) {
                        return;
                    }
                }
                SystemClock.sleep(200);
            }
            fail("The task reminder was not posted.");
        } finally {
            session.clear();
            reminders.cancel();
        }
    }
}
