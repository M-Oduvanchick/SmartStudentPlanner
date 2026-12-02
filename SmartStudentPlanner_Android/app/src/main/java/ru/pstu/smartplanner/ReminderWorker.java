package ru.pstu.smartplanner;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.util.Objects;
import java.util.concurrent.TimeUnit;

public class ReminderWorker extends Worker {
    private static final String CHANNEL_ID = "planner_reminders";

    public ReminderWorker(@NonNull Context context, @NonNull WorkerParameters parameters) {
        super(context, parameters);
    }

    @NonNull
    @Override
    public Result doWork() {
        Context context = getApplicationContext();
        Session session = new Session(context);
        long plannedTime = getInputData().getLong("time", 0);
        if (!session.remindersEnabled() || session.token() == null
                || !Objects.equals(session.account(), getInputData().getString("account"))
                || System.currentTimeMillis() - plannedTime > TimeUnit.HOURS.toMillis(1)
                || !hasPermission(context)) {
            return Result.success();
        }

        NotificationManager notifications = context.getSystemService(NotificationManager.class);
        if (Build.VERSION.SDK_INT >= 26) {
            notifications.createNotificationChannel(new NotificationChannel(CHANNEL_ID,
                    "Напоминания планера", NotificationManager.IMPORTANCE_DEFAULT));
        }

        Intent launch = new Intent(context, MainActivity.class)
                .setFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        PendingIntent openApp = PendingIntent.getActivity(context, 0, launch, PendingIntent.FLAG_IMMUTABLE);
        notifications.notify(getInputData().getString("id"), 0,
                new NotificationCompat.Builder(context, CHANNEL_ID)
                        .setSmallIcon(android.R.drawable.ic_popup_reminder)
                        .setContentTitle(getInputData().getString("title"))
                        .setContentText(getInputData().getString("message"))
                        .setVisibility(NotificationCompat.VISIBILITY_PRIVATE)
                        .setAutoCancel(true)
                        .setContentIntent(openApp)
                        .build());
        return Result.success();
    }

    static boolean hasPermission(Context context) {
        return Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context,
                Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED;
    }
}
