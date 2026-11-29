package ru.pstu.smartplanner;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.graphics.Typeface;
import android.os.LocaleList;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import java.time.LocalDate;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.function.Consumer;

final class PlannerViews {
    static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("EEEE, dd.MM.uuuu", RussianActivity.RUSSIAN);
    static final DateTimeFormatter DATE_TIME = DateTimeFormatter.ofPattern("dd.MM, HH:mm", RussianActivity.RUSSIAN);

    static int dp(Context context, int size) {
        return Math.round(size * context.getResources().getDisplayMetrics().density);
    }

    static void applyInsets(View view) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            target.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return windowInsets;
        });
        ViewCompat.requestApplyInsets(view);
    }

    static TextView text(LinearLayout parent, String value, int size, boolean heading) {
        TextView text = new TextView(parent.getContext());
        text.setText(value);
        text.setTextSize(size);
        if (heading) {
            text.setTypeface(null, Typeface.BOLD);
            ViewCompat.setAccessibilityHeading(text, true);
        }
        int gap = dp(parent.getContext(), 5);
        text.setPadding(0, gap, 0, gap);
        parent.addView(text);
        return text;
    }

    static Button button(LinearLayout parent, String label, Runnable action) {
        Button button = new Button(parent.getContext());
        button.setText(label);
        button.setOnClickListener(view -> action.run());
        parent.addView(button);
        return button;
    }

    static LinearLayout column(Context context, int padding) {
        LinearLayout column = new LinearLayout(context);
        column.setOrientation(LinearLayout.VERTICAL);
        int edge = dp(context, padding);
        column.setPadding(edge, edge, edge, edge);
        return column;
    }

    static LinearLayout row(LinearLayout parent) {
        LinearLayout row = new LinearLayout(parent.getContext());
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    static void rowButton(LinearLayout row, String label, Runnable action) {
        Button button = button(row, label, action);
        button.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
    }

    static EditText field(LinearLayout parent, String hint, String value, int maxLength, boolean multiLine) {
        EditText input = new EditText(parent.getContext());
        input.setHint(hint);
        input.setText(value);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | (multiLine ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : InputType.TYPE_TEXT_FLAG_CAP_SENTENCES));
        input.setImeHintLocales(new LocaleList(RussianActivity.RUSSIAN));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        parent.addView(input, new LinearLayout.LayoutParams(-1, -2));
        return input;
    }

    static void pickDay(Context context, LocalDate current, Consumer<LocalDate> selected) {
        new DatePickerDialog(context, (view, year, month, day) ->
                selected.accept(LocalDate.of(year, month + 1, day)),
                current.getYear(), current.getMonthValue() - 1, current.getDayOfMonth()).show();
    }

    static void pickDateTime(Context context, ZonedDateTime current,
                             Consumer<ZonedDateTime> selected) {
        pickDay(context, current.toLocalDate(), date ->
                new TimePickerDialog(context, (view, hour, minute) ->
                        selected.accept(date.atTime(hour, minute).atZone(current.getZone())),
                        current.getHour(), current.getMinute(), true).show());
    }
}
