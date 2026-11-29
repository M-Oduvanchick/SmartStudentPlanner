package ru.pstu.smartplanner;

import android.content.Intent;
import android.os.Bundle;
import android.widget.Button;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Response;

public class MainActivity extends AppCompatActivity {
    private Call<TokenResponse> loginCall;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        Session session = new Session(this);
        if (session.token() != null) {
            openPlanner();
            return;
        }

        setContentView(R.layout.activity_login);
        PlannerViews.applyInsets(findViewById(android.R.id.content));
        EditText identifier = findViewById(R.id.etIdentifier);
        EditText password = findViewById(R.id.etPassword);
        TextView status = findViewById(R.id.tvStatus);
        Button login = findViewById(R.id.btnLogin);
        Button register = findViewById(R.id.btnGoToRegister);

        login.setOnClickListener(view -> {
            String name = identifier.getText().toString().trim();
            String secret = password.getText().toString();
            if (name.isEmpty() || secret.isEmpty()) {
                status.setText("Введите логин и пароль.");
                return;
            }
            login.setEnabled(false);
            register.setEnabled(false);
            status.setText("Вход…");
            loginCall = ApiClient.getApi().login(new LoginRequest(name, secret));
            loginCall.enqueue(new Callback<TokenResponse>() {
                @Override
                public void onResponse(Call<TokenResponse> call, Response<TokenResponse> response) {
                    if (call.isCanceled() || isFinishing()) {
                        return;
                    }
                    TokenResponse token = response.body();
                    if (response.isSuccessful() && token != null && token.access_token != null
                            && !token.access_token.isEmpty()) {
                        session.save(token.access_token);
                        openPlanner();
                        return;
                    }
                    login.setEnabled(true);
                    register.setEnabled(true);
                    status.setText(ApiClient.errorMessage(response.code()));
                }

                @Override
                public void onFailure(Call<TokenResponse> call, Throwable error) {
                    if (!call.isCanceled() && !isFinishing()) {
                        login.setEnabled(true);
                        register.setEnabled(true);
                        status.setText("Сервер недоступен. Попробуйте ещё раз.");
                    }
                }
            });
        });
        register.setOnClickListener(view ->
                startActivity(new Intent(this, RegisterActivity.class)));
    }

    private void openPlanner() {
        startActivity(new Intent(this, PlannerActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        if (loginCall != null) {
            loginCall.cancel();
        }
        super.onDestroy();
    }
}
