package ru.pstu.smartplanner;

import java.util.concurrent.TimeUnit;

import com.google.gson.GsonBuilder;
import okhttp3.OkHttpClient;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

final class ApiClient {
    private static final ApiService API = new Retrofit.Builder()
            .baseUrl(BuildConfig.API_BASE_URL)
            .client(new OkHttpClient.Builder().readTimeout(45, TimeUnit.SECONDS).build())
            .addConverterFactory(GsonConverterFactory.create(new GsonBuilder().serializeNulls().create()))
            .build().create(ApiService.class);

    static ApiService getApi() {
        return API;
    }

    static String errorMessage(int status) {
        switch (status) {
            case 400:
            case 422:
                return "Проверьте заполненные поля.";
            case 401:
                return "Неверный логин или пароль.";
            case 404:
                return "Запись не найдена.";
            case 409:
                return "Такая запись уже существует.";
            case 502:
                return "Источник расписания ПНИПУ временно недоступен.";
            default:
                return "Ошибка сервера (" + status + "). Попробуйте ещё раз.";
        }
    }
}
