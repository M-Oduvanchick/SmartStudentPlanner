package ru.pstu.smartplanner;

import android.Manifest;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.widget.Button;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.appcompat.app.AlertDialog;

import com.google.android.material.bottomnavigation.BottomNavigationView;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.navigation.NavigationBarView;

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
    private TextView screenTitle;
    private BottomNavigationView tabs;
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
        root.setBackgroundColor(color(this, R.color.planner_background));
        setContentView(root);
        applyInsets(root);

        LinearLayout header = column(this, 0);
        header.setPadding(dp(this, 20), dp(this, 12), dp(this, 16), dp(this, 8));
        root.addView(header);
        LinearLayout heading = row(header);
        LinearLayout headingText = weightedColumn(heading);
        screenTitle = text(headingText, "Планер", 30, true);
        account = subtle(headingText, "", 13);
        ImageButton profile = iconButton(heading, R.drawable.ic_planner_profile, "Профиль", R.color.planner_accent);
        profile.setBackgroundTintList(ColorStateList.valueOf(color(this, R.color.planner_accent_soft)));
        profile.setOnClickListener(view -> openProfile());
        status = subtle(header, "", 14);
        status.setAccessibilityLiveRegion(TextView.ACCESSIBILITY_LIVE_REGION_POLITE);
        status.setVisibility(TextView.GONE);

        scroll = new ScrollView(this);
        scroll.setClipToPadding(false);
        root.addView(scroll, new LinearLayout.LayoutParams(-1, 0, 1));
        body = column(this, 0);
        body.setPadding(dp(this, 20), dp(this, 6), dp(this, 20), dp(this, 14));
        scroll.addView(body);

        LocalDate day = state == null ? LocalDate.now(PERM) : LocalDate.ofEpochDay(state.getLong("day"));
        if (state != null && state.getString("section") != null) {
            section = EntriesScreen.Section.valueOf(state.getString("section"));
        }
        setupTabs(root);
        schedule = new ScheduleScreen(this, body, day);
        entries = new EntriesScreen(this, body);
        loadAccount();
    }

    private void setupTabs(LinearLayout root) {
        tabs = new BottomNavigationView(this);
        tabs.inflateMenu(R.menu.planner_tabs);
        tabs.setBackgroundColor(color(this, R.color.planner_surface));
        tabs.setElevation(dp(this, 5));
        tabs.setLabelVisibilityMode(NavigationBarView.LABEL_VISIBILITY_LABELED);
        ColorStateList colors = new ColorStateList(
                new int[][]{{android.R.attr.state_checked}, {}},
                new int[]{color(this, R.color.planner_accent), color(this, R.color.planner_muted)});
        tabs.setItemTextColor(colors);
        tabs.setItemIconTintList(colors);
        tabs.setItemActiveIndicatorEnabled(true);
        tabs.setItemActiveIndicatorColor(ColorStateList.valueOf(color(this, R.color.planner_accent_soft)));
        int selected = R.id.tab_schedule;
        if (section == EntriesScreen.Section.TASKS) {
            selected = R.id.tab_tasks;
        } else if (section == EntriesScreen.Section.HOMEWORKS) {
            selected = R.id.tab_homework;
        } else if (section == EntriesScreen.Section.NOTES) {
            selected = R.id.tab_notes;
        }
        tabs.setSelectedItemId(selected);
        tabs.setOnItemSelectedListener(item -> {
            if (activeCall != null) {
                return false;
            }
            showSection(sectionFor(item.getItemId()));
            return true;
        });
        tabs.setOnItemReselectedListener(item -> showSection(section));
        tabs.setVisibility(LinearLayout.GONE);
        root.addView(tabs, new LinearLayout.LayoutParams(-1, -2));
    }

    private static EntriesScreen.Section sectionFor(int tabId) {
        if (tabId == R.id.tab_tasks) {
            return EntriesScreen.Section.TASKS;
        }
        if (tabId == R.id.tab_homework) {
            return EntriesScreen.Section.HOMEWORKS;
        }
        if (tabId == R.id.tab_notes) {
            return EntriesScreen.Section.NOTES;
        }
        return null;
    }

    private void openProfile() {
        LinearLayout content = column(this, 20);
        reminderToggle = secondaryButton(content, "", this::toggleReminders);
        reminderToggle.setEnabled(session.account() != null);
        updateReminderLabel();
        AlertDialog dialog = new MaterialAlertDialogBuilder(this).setTitle("Профиль")
                .setView(content)
                .setNegativeButton("Закрыть", null)
                .setPositiveButton("Выйти", (ignored, choice) -> returnToLogin(false))
                .create();
        dialog.setOnDismissListener(ignored -> reminderToggle = null);
        dialog.show();
    }

    private void loadAccount() {
        body.removeAllViews();
        button(body, "Повторить подключение", this::loadAccount);
        request(ApiClient.getApi().getMe(bearer()), user -> {
            session.saveAccount(user.id);
            if (reminderToggle != null) {
                reminderToggle.setEnabled(true);
            }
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
        String title = next == null ? "Расписание" : next.title;
        setTitle(title);
        screenTitle.setText(title);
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
        if (reminderToggle != null) {
            reminderToggle.setText(session.remindersEnabled() ? "Отключить напоминания" : "Включить напоминания");
        }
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
