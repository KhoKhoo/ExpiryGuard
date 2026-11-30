package com.expiryguard.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;

import androidx.appcompat.app.AppCompatActivity;

public class LoginActivity extends AppCompatActivity {
    private EditText etEmail, etPassword;
    private TextView tvEmailError, tvPasswordError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_login);

        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        tvEmailError = findViewById(R.id.etEmailError);
        tvPasswordError = findViewById(R.id.etPasswordError);

        findViewById(R.id.btnLogin).setOnClickListener(v -> attemptLogin());
        findViewById(R.id.btnGoSignUp).setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));
        etPassword.setOnEditorActionListener((tv, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) {
                attemptLogin();
                return true;
            }
            return false;
        });
    }

    private void attemptLogin() {
        clearErrors();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();

        boolean ok = true;
        if (email.isEmpty() || !android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError(etEmail, tvEmailError, R.string.err_email_invalid);
            ok = false;
        }
        if (password.isEmpty()) {
            showError(etPassword, tvPasswordError, R.string.err_password_short);
            ok = false;
        }
        if (!ok) return;

        User user = new DatabaseHelper(this).login(email, password);
        if (user == null) {
            showError(etPassword, tvPasswordError, R.string.err_login_failed);
            return;
        }
        Prefs.setUserId(this, user.id);
        Intent i = new Intent(this, MainActivity.class);
        i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(i);
    }

    private void showError(EditText field, TextView error, int message) {
        error.setText(message);
        error.setVisibility(View.VISIBLE);
        field.setBackgroundResource(R.drawable.bg_field_error);
    }

    private void clearErrors() {
        tvEmailError.setVisibility(View.GONE);
        tvPasswordError.setVisibility(View.GONE);
        etEmail.setBackgroundResource(R.drawable.bg_field);
        etPassword.setBackgroundResource(R.drawable.bg_field);
    }
}
