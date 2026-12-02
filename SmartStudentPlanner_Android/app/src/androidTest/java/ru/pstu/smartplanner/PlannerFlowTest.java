package ru.pstu.smartplanner;

import android.content.Context;
import android.content.Intent;
import android.os.SystemClock;
import android.view.View;
import android.widget.DatePicker;
import android.widget.EditText;

import androidx.test.espresso.NoMatchingViewException;
import androidx.test.espresso.UiController;
import androidx.test.espresso.ViewAction;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import androidx.test.platform.app.InstrumentationRegistry;

import org.hamcrest.Matcher;
import org.junit.Test;
import org.junit.runner.RunWith;

import java.time.LocalDate;

import static androidx.test.espresso.Espresso.closeSoftKeyboard;
import static androidx.test.espresso.Espresso.onView;
import static androidx.test.espresso.action.ViewActions.click;
import static androidx.test.espresso.action.ViewActions.replaceText;
import static androidx.test.espresso.action.ViewActions.scrollTo;
import static androidx.test.espresso.assertion.ViewAssertions.matches;
import static androidx.test.espresso.matcher.RootMatchers.isDialog;
import static androidx.test.espresso.matcher.ViewMatchers.isAssignableFrom;
import static androidx.test.espresso.matcher.ViewMatchers.isDisplayed;
import static androidx.test.espresso.matcher.ViewMatchers.withContentDescription;
import static androidx.test.espresso.matcher.ViewMatchers.withHint;
import static androidx.test.espresso.matcher.ViewMatchers.withId;
import static androidx.test.espresso.matcher.ViewMatchers.withText;
import static org.hamcrest.Matchers.startsWith;
import static org.junit.Assert.assertEquals;
import static org.junit.Assume.assumeTrue;

@RunWith(AndroidJUnit4.class)
public class PlannerFlowTest {
    @Test
    public void registersImportsScheduleAndKeepsCompletedWorkAfterRelaunch() {
        // Run against the backend's test_schedule_api workbook fixture.
        assumeTrue("true".equals(InstrumentationRegistry.getArguments().getString("plannerSmokeFixture")));
        Context app = InstrumentationRegistry.getInstrumentation().getTargetContext();
        new Session(app).clear();
        launch(app);

        String username = "android_" + System.currentTimeMillis();
        String password = "test-planner-password";
        visible(withId(R.id.btnGoToRegister));
        onView(withId(R.id.btnGoToRegister)).perform(click());
        onView(withId(R.id.etUsername)).perform(replaceText(username));
        onView(withId(R.id.etEmail)).perform(replaceText(username + "@example.org"));
        onView(withId(R.id.etPassword)).perform(replaceText(password));
        closeSoftKeyboard();
        onView(withId(R.id.btnRegister)).perform(click());
        visible(withText("Аккаунт создан. Вернитесь на экран входа."));
        onView(withId(R.id.btnGoToLogin)).perform(click());

        onView(withId(R.id.etIdentifier)).perform(replaceText(username));
        onView(withId(R.id.etPassword)).perform(replaceText("wrong-password"));
        closeSoftKeyboard();
        onView(withId(R.id.btnLogin)).perform(click());
        visible(withText("Неверный логин или пароль."));
        onView(withId(R.id.etPassword)).perform(replaceText(password));
        closeSoftKeyboard();
        onView(withId(R.id.btnLogin)).perform(click());
        visible(withText("Аккаунт: " + username));

        clickText("Выбрать группу");
        onView(withHint("Название группы")).check((view, error) -> {
            if (error != null) {
                throw error;
            }
            assertEquals("ru", view.getResources().getConfiguration().getLocales().get(0).getLanguage());
            assertEquals("ru", ((EditText) view).getImeHintLocales().get(0).getLanguage());
        });
        onView(withHint("Название группы")).perform(replaceText("ИВТ-25-1б"));
        closeSoftKeyboard();
        clickText("Найти");
        clickText(startsWith("До смены"));
        visible(withText("ИВТ-25-1б"));
        clickText("Выбрать дату");
        setDate(LocalDate.of(2026, 11, 30));
        visible(withText("08:00–09:30"));
        visible(withText("БАЗЫ ДАННЫХ"));

        onView(withId(R.id.tab_tasks)).perform(click());
        clickText("Добавить задачу");
        onView(withHint("Название")).perform(replaceText("Подготовить отчёт"));
        chooseDeadline();
        clickText("Сохранить");
        visible(withText("Подготовить отчёт"));

        onView(withId(R.id.tab_homework)).perform(click());
        clickText("Добавить ДЗ");
        onView(withHint("Предмет")).perform(replaceText("Базы данных"));
        onView(withHint("Описание")).perform(replaceText("Выполнить лабораторную"));
        chooseDeadline();
        clickText("Сохранить");
        visible(withText("Выполнить лабораторную"));

        onView(withId(R.id.tab_tasks)).perform(click());
        onView(withText("Отметить выполненным")).perform(scrollTo(), click());
        visible(withText("Выполнено · Средний"));

        launch(app);
        visible(withText("Аккаунт: " + username));
        visible(withText("ИВТ-25-1б"));
        onView(withId(R.id.tab_tasks)).perform(click());
        visible(withText("Подготовить отчёт"));
        visible(withText("Выполнено · Средний"));
        onView(withId(R.id.tab_homework)).perform(click());
        visible(withText("Выполнить лабораторную"));
        onView(withContentDescription("Профиль")).perform(click());
        clickText("Выйти");
        visible(withId(R.id.btnLogin));
    }

    private static void launch(Context app) {
        app.startActivity(new Intent(app, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private static void chooseDeadline() {
        closeSoftKeyboard();
        onView(withText("Срок: Выбрать")).perform(scrollTo(), click());
        setDate(LocalDate.now(PlannerActivity.PERM).plusDays(2));
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
    }

    private static void setDate(LocalDate date) {
        onView(isAssignableFrom(DatePicker.class)).perform(new ViewAction() {
            @Override
            public Matcher<View> getConstraints() {
                return isAssignableFrom(DatePicker.class);
            }

            @Override
            public String getDescription() {
                return "select date " + date;
            }

            @Override
            public void perform(UiController controller, View view) {
                ((DatePicker) view).updateDate(date.getYear(), date.getMonthValue() - 1, date.getDayOfMonth());
            }
        });
        onView(withId(android.R.id.button1)).inRoot(isDialog()).perform(click());
    }

    private static void clickText(String label) {
        clickText(org.hamcrest.Matchers.is(label));
    }

    private static void clickText(Matcher<String> label) {
        Matcher<View> view = withText(label);
        visible(view);
        onView(view).perform(click());
    }

    private static void visible(Matcher<View> view) {
        long deadline = SystemClock.uptimeMillis() + 45_000;
        while (true) {
            try {
                onView(view).check(matches(isDisplayed()));
                return;
            } catch (NoMatchingViewException | AssertionError error) {
                if (SystemClock.uptimeMillis() >= deadline) {
                    throw error;
                }
                SystemClock.sleep(200);
            }
        }
    }
}
