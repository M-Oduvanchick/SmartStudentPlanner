package ru.pstu.smartplanner;

import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.os.LocaleList;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.Gravity;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.LinearLayout;
import android.widget.Space;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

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

    static int color(Context context, int resource) {
        return ContextCompat.getColor(context, resource);
    }

    static GradientDrawable background(Context context, int resource, int radius) {
        GradientDrawable background = new GradientDrawable();
        background.setColor(color(context, resource));
        background.setCornerRadius(dp(context, radius));
        return background;
    }

    static void applyInsets(View view) {
        ViewCompat.setOnApplyWindowInsetsListener(view, (target, windowInsets) -> {
            Insets insets = windowInsets.getInsets(WindowInsetsCompat.Type.systemBars()
                    | WindowInsetsCompat.Type.displayCutout() | WindowInsetsCompat.Type.ime());
            target.setPadding(insets.left, insets.top, insets.right, insets.bottom);
            return WindowInsetsCompat.CONSUMED;
        });
        ViewCompat.requestApplyInsets(view);
    }

    static TextView text(LinearLayout parent, String value, int size, boolean heading) {
        TextView text = new TextView(parent.getContext());
        text.setText(value);
        text.setTextSize(size);
        text.setTextColor(color(parent.getContext(), R.color.planner_ink));
        if (heading) {
            text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            ViewCompat.setAccessibilityHeading(text, true);
        }
        int gap = dp(parent.getContext(), 3);
        text.setPadding(0, gap, 0, gap);
        parent.addView(text);
        return text;
    }

    static TextView subtle(LinearLayout parent, String value, int size) {
        TextView text = text(parent, value, size, false);
        text.setTextColor(color(parent.getContext(), R.color.planner_muted));
        return text;
    }

    static TextView pill(LinearLayout parent, String value, int background, int foreground) {
        Context context = parent.getContext();
        TextView label = text(parent, value, 13, false);
        label.setTextColor(color(context, foreground));
        label.setBackground(background(context, background, 12));
        label.setPadding(dp(context, 10), dp(context, 5), dp(context, 10), dp(context, 5));
        label.setLayoutParams(new LinearLayout.LayoutParams(-2, -2));
        return label;
    }

    static void space(LinearLayout parent, int size) {
        parent.addView(new Space(parent.getContext()), new LinearLayout.LayoutParams(-1, dp(parent.getContext(), size)));
    }

    static MaterialButton button(LinearLayout parent, String label, Runnable action) {
        MaterialButton button = new MaterialButton(parent.getContext());
        button.setText(label);
        button.setAllCaps(false);
        button.setOnClickListener(view -> action.run());
        parent.addView(button, new LinearLayout.LayoutParams(-1, -2));
        return button;
    }

    static MaterialButton secondaryButton(LinearLayout parent, String label, Runnable action) {
        MaterialButton button = button(parent, label, action);
        button.setBackgroundTintList(ColorStateList.valueOf(color(parent.getContext(), R.color.planner_accent_soft)));
        button.setTextColor(color(parent.getContext(), R.color.planner_accent));
        return button;
    }

    static ImageButton iconButton(LinearLayout parent, int icon, String label, int tint) {
        Context context = parent.getContext();
        ImageButton button = new ImageButton(context);
        button.setImageResource(icon);
        button.setImageTintList(ColorStateList.valueOf(color(context, tint)));
        button.setContentDescription(label);
        Drawable mask = background(context, R.color.planner_ink, 14);
        button.setBackground(new RippleDrawable(
                ColorStateList.valueOf(color(context, R.color.planner_border)), null, mask));
        parent.addView(button, new LinearLayout.LayoutParams(dp(context, 48), dp(context, 48)));
        return button;
    }

    static LinearLayout card(LinearLayout parent) {
        Context context = parent.getContext();
        LinearLayout card = column(context, 16);
        card.setBackgroundResource(R.drawable.planner_card);
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(context, 12);
        parent.addView(card, layout);
        return card;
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
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row, new LinearLayout.LayoutParams(-1, -2));
        return row;
    }

    static LinearLayout weightedColumn(LinearLayout row) {
        LinearLayout column = column(row.getContext(), 0);
        row.addView(column, new LinearLayout.LayoutParams(0, -2, 1));
        return column;
    }

    static EditText field(LinearLayout parent, String hint, String value, int maxLength, boolean multiLine) {
        Context context = parent.getContext();
        TextInputLayout box = new TextInputLayout(context);
        box.setBoxBackgroundMode(TextInputLayout.BOX_BACKGROUND_OUTLINE);
        box.setHint(hint);
        TextInputEditText input = new TextInputEditText(box.getContext());
        input.setText(value);
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | (multiLine ? InputType.TYPE_TEXT_FLAG_MULTI_LINE : InputType.TYPE_TEXT_FLAG_CAP_SENTENCES));
        if (multiLine) {
            input.setMinLines(2);
        } else {
            input.setSingleLine();
        }
        input.setImeHintLocales(new LocaleList(RussianActivity.RUSSIAN));
        input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        box.addView(input, new LinearLayout.LayoutParams(-1, -2));
        LinearLayout.LayoutParams layout = new LinearLayout.LayoutParams(-1, -2);
        layout.bottomMargin = dp(context, 12);
        parent.addView(box, layout);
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
