package ru.pstu.smartplanner;

import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class RegisterActivity extends AppCompatActivity {
    private Call<UserResponse> registration;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        setContentView(R.layout.activity_register);
        PlannerViews.applyInsets(findViewById(android.R.id.content));

        EditText username = findViewById(R.id.etUsername);
        EditText email = findViewById(R.id.etEmail);
        EditText password = findViewById(R.id.etPassword);
        TextView status = findViewById(R.id.tvStatus);
        Button register = findViewById(R.id.btnRegister);
        findViewById(R.id.btnGoToLogin).setOnClickListener(view -> finish());

        register.setOnClickListener(view -> {
            String name = username.getText().toString().trim();
            String address = email.getText().toString().trim();
            String secret = password.getText().toString();
            if (!name.matches("[a-zA-Z0-9_.-]{3,50}")) {
                username.setError("От 3 до 50 символов: латиница, цифры, точка, дефис или _.");
                return;
            }
            if (address.isEmpty()) {
                email.setError("Введите email.");
                return;
            }
            if (secret.length() < 8 || secret.length() > 128) {
                password.setError("От 8 до 128 символов.");
                return;
            }
            register.setEnabled(false);
            status.setText("Регистрация…");
            registration = ApiClient.getApi().register(new RegisterRequest(name, address, secret));
            registration.enqueue(new Callback<UserResponse>() {
                @Override
                public void onResponse(Call<UserResponse> call, Response<UserResponse> response) {
                    if (call.isCanceled() || isFinishing()) {
                        return;
                    }
                    if (response.isSuccessful()) {
                        status.setText("Аккаунт создан. Вернитесь на экран входа.");
                        return;
                    }
                    register.setEnabled(true);
                    status.setText(response.code() == 409
                            ? "Логин или email уже используется."
                            : ApiClient.errorMessage(response.code()));
                }

                @Override
                public void onFailure(Call<UserResponse> call, Throwable error) {
                    if (!call.isCanceled() && !isFinishing()) {
                        register.setEnabled(true);
                        status.setText("Сервер недоступен. Попробуйте ещё раз.");
                    }
                }
            });
        });
    }

    @Override
    protected void onDestroy() {
        if (registration != null) {
            registration.cancel();
        }
        super.onDestroy();
    }
}
