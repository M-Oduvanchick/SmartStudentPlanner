package ru.pstu.smartplanner;

import android.Manifest;
import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import java.util.function.IntPredicate;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

import static ru.pstu.smartplanner.PlannerViews.*;

public class PlannerActivity extends RussianActivity {
    static final ZoneId PERM = ZoneId.of("Asia/Yekaterinburg");

    private Session session;
    private Call<?> activeCall;
    private TextView status;
    private TextView account;
    private LinearLayout tabs;
    private LinearLayout body;
    private ScrollView scroll;
    private ScheduleScreen schedule;
    private EntriesScreen entries;
    private EntriesScreen.Section section;
    private ReminderScheduler reminders;
    private Button reminderToggle;
    private final Map<String, Integer> reminderRevisions = new HashMap<>();
    private final ActivityResultLauncher<String> notificationPermission = registerForActivityResult(
            new ActivityResultContracts.RequestPermission(), allowed -> {
                if (allowed) {
                    enableReminders();
                } else {
                    showError("Разрешите уведомления в настройках Android.");
                }
            });

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        session = new Session(this);
        if (session.token() == null) {
            returnToLogin(false);
            return;
        }

        reminders = new ReminderScheduler(this, session);
        LinearLayout root = column(this, 0);
        setContentView(root);
        applyInsets(root);

        LinearLayout header = column(this, 12);
        root.addView(header);
        account = text(header, "", 17, true);
        status = text(header, "", 14, false);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setVisibility(TextView.GONE);

        tabs = column(this, 0);
        header.addView(tabs);
        LinearLayout firstRow = row(tabs);
        rowButton(firstRow, "Расписание", () -> showSection(null));
        rowButton(firstRow, "Задачи", () -> showSection(EntriesScreen.Section.TASKS));
        LinearLayout secondRow = row(tabs);
        rowButton(secondRow, "Домашние задания", () -> showSection(EntriesScreen.Section.HOMEWORKS));
        rowButton(secondRow, "Заметки", () -> showSection(EntriesScreen.Section.NOTES));
        tabs.setVisibility(LinearLayout.GONE);

        scroll = new ScrollView(this);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        body = column(this, 16);
        scroll.addView(body);
        LinearLayout footer = column(this, 8);
        root.addView(footer);
        LinearLayout footerActions = row(footer);
        reminderToggle = button(footerActions, "", this::toggleReminders);
        reminderToggle.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        reminderToggle.setEnabled(false);
        updateReminderLabel();
        rowButton(footerActions, "Выйти", () -> returnToLogin(false));

        LocalDate day = state == null ? LocalDate.now(PERM) : LocalDate.ofEpochDay(state.getLong("day"));
        if (state != null && state.getString("section") != null) {
            section = EntriesScreen.Section.valueOf(state.getString("section"));
        }
        schedule = new ScheduleScreen(this, body, day);
        entries = new EntriesScreen(this, body);
        loadAccount();
    }

    private void loadAccount() {
        body.removeAllViews();
        button(body, "Повторить подключение", this::loadAccount);
        request(ApiClient.getApi().getMe(bearer()), user -> {
            session.saveAccount(user.id);
            reminderToggle.setEnabled(true);
            syncReminders();
            account.setText("Аккаунт: " + user.username);
            tabs.setVisibility(LinearLayout.VISIBLE);
            showSection(section);
        });
    }

    private void showSection(EntriesScreen.Section next) {
        if (activeCall != null) {
            return;
        }
        section = next;
        showStatus("");
        scroll.scrollTo(0, 0);
        setTitle(next == null ? "Расписание" : next.title);
        if (next == null) {
            schedule.load();
        } else {
            entries.load(next);
        }
    }

    String bearer() {
        return "Bearer " + session.token();
    }

    void updateLessonReminders(Schedule value) {
        invalidateReminderData("schedule");
        reminders.scheduleLessons(value);
    }

    void updateEntryReminders(EntriesScreen.Section list, List<PlannerEntry> values) {
        invalidateReminderData(list.path);
        reminders.scheduleEntries(list, values);
    }

    void updateEntryReminder(EntriesScreen.Section list, String id, PlannerEntry value) {
        invalidateReminderData(list.path);
        reminders.replaceEntry(list, id, value);
    }

    private int invalidateReminderData(String key) {
        int version = reminderRevisions.getOrDefault(key, 0) + 1;
        reminderRevisions.put(key, version);
        return version;
    }

    private void toggleReminders() {
        if (session.remindersEnabled()) {
            session.setRemindersEnabled(false);
            reminders.cancel();
            updateReminderLabel();
        } else if (ReminderWorker.hasPermission(this)) {
            enableReminders();
        } else {
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS);
        }
    }

    private void enableReminders() {
        if (isFinishing() || session.account() == null) {
            return;
        }
        session.setRemindersEnabled(true);
        updateReminderLabel();
        syncReminders();
    }

    private void updateReminderLabel() {
        reminderToggle.setText(session.remindersEnabled() ? "Отключить напоминания" : "Включить напоминания");
    }

    private void syncReminders() {
        if (!session.remindersEnabled()) {
            return;
        }
        ApiService api = ApiClient.getApi();
        syncReminderData("schedule", api.getSchedule(bearer()), reminders::scheduleLessons, true);
        for (EntriesScreen.Section list : new EntriesScreen.Section[]{
                EntriesScreen.Section.TASKS, EntriesScreen.Section.HOMEWORKS}) {
            syncReminderData(list.path, api.getEntries(bearer(), list.path),
                    entries -> reminders.scheduleEntries(list, entries), false);
        }
    }

    private <T> void syncReminderData(String key, Call<T> call, Consumer<T> update,
                                      boolean clearWhenMissing) {
        int revision = invalidateReminderData(key);
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> request, Response<T> response) {
                if (revision != reminderRevisions.getOrDefault(key, 0) || isFinishing() || isDestroyed()) {
                    return;
                }
                if ((response.isSuccessful() && response.body() != null)
                        || (clearWhenMissing && response.code() == 404)) {
                    update.accept(response.body());
                }
            }

            @Override
            public void onFailure(Call<T> request, Throwable error) {
                // Preserve notifications already scheduled from the last successful response.
            }
        });
    }

    <T> void request(Call<T> call, Consumer<T> success) {
        request(call, success, code -> false);
    }

    <T> void request(Call<T> call, Consumer<T> success, IntPredicate handledError) {
        if (activeCall != null || isFinishing()) {
            return;
        }
        activeCall = call;
        showStatus("Загрузка…");
        call.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> completed, Response<T> response) {
                if (!finishRequest(completed)) {
                    return;
                }
                showStatus("");
                if (response.isSuccessful()) {
                    if (response.code() == 204 || response.body() != null) {
                        success.accept(response.body());
                    } else {
                        showError("Сервер вернул пустой ответ.");
                    }
                } else if (response.code() == 401) {
                    returnToLogin(true);
                } else if (ApiClient.isMissingRoute(response)) {
                    showError("В подключённой версии сервера нет этой функции. Обновите сервер.");
                } else if (!handledError.test(response.code())) {
                    showError(ApiClient.errorMessage(response.code()));
                }
            }

            @Override
            public void onFailure(Call<T> completed, Throwable error) {
                if (finishRequest(completed)) {
                    showError("Нет связи с сервером. Попробуйте ещё раз.");
                }
            }
        });
    }

    private boolean finishRequest(Call<?> completed) {
        if (activeCall != completed || completed.isCanceled() || isFinishing() || isDestroyed()) {
            return false;
        }
        activeCall = null;
        return true;
    }

    void showError(String message) {
        showStatus(message);
        Toast.makeText(this, message, Toast.LENGTH_LONG).show();
    }

    private void showStatus(String message) {
        status.setText(message);
        status.setVisibility(message.isEmpty() ? TextView.GONE : TextView.VISIBLE);
    }

    private void returnToLogin(boolean expired) {
        if (activeCall != null) {
            activeCall.cancel();
        }
        session.clear();
        if (reminders != null) {
            reminders.cancel();
        }
        if (expired) {
            Toast.makeText(this, "Срок сессии истёк. Войдите снова.", Toast.LENGTH_LONG).show();
        }
        Intent login = new Intent(this, MainActivity.class);
        login.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(login);
        finish();
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        state.putLong("day", schedule == null ? LocalDate.now(PERM).toEpochDay() : schedule.day().toEpochDay());
        if (section != null) {
            state.putString("section", section.name());
        }
        super.onSaveInstanceState(state);
    }

    @Override
    protected void onDestroy() {
        if (activeCall != null) {
            activeCall.cancel();
        }
        super.onDestroy();
    }
}
