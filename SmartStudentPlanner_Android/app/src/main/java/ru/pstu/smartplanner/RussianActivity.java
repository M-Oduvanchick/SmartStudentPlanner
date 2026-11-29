package ru.pstu.smartplanner;

import android.content.Context;
import android.content.res.Configuration;

import androidx.appcompat.app.AppCompatActivity;

import java.util.Locale;

abstract class RussianActivity extends AppCompatActivity {
    static final Locale RUSSIAN = Locale.forLanguageTag("ru-RU");

    @Override
    protected void attachBaseContext(Context base) {
        Configuration configuration = new Configuration(base.getResources().getConfiguration());
        configuration.setLocale(RUSSIAN);
        super.attachBaseContext(base.createConfigurationContext(configuration));
    }
}
