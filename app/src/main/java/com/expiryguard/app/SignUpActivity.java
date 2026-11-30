package com.expiryguard.app;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;

public class SignUpActivity extends AppCompatActivity {
    private static final int MIN_PASSWORD = 6;

    private EditText etName, etEmail, etPassword, etConfirm;
    private TextView tvNameError, tvEmailError, tvPasswordError, tvConfirmError;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_sign_up);

        etName = findViewById(R.id.etName);
        etEmail = findViewById(R.id.etEmail);
        etPassword = findViewById(R.id.etPassword);
        etConfirm = findViewById(R.id.etConfirm);
        tvNameError = findViewById(R.id.etNameError);
        tvEmailError = findViewById(R.id.etEmailError);
        tvPasswordError = findViewById(R.id.etPasswordError);
        tvConfirmError = findViewById(R.id.etConfirmError);

        findViewById(R.id.btnSignUp).setOnClickListener(v -> attemptSignUp());
        findViewById(R.id.btnGoLogin).setOnClickListener(v -> finish()); // back to Login
        etConfirm.setOnEditorActionListener((tv, action, event) -> {
            if (action == EditorInfo.IME_ACTION_DONE) {
                attemptSignUp();
                return true;
            }
            return false;
        });
    }

    private void attemptSignUp() {
        clearErrors();
        String name = etName.getText().toString().trim();
        String email = etEmail.getText().toString().trim();
        String password = etPassword.getText().toString();
        String confirm = etConfirm.getText().toString();

        boolean ok = true;
        if (name.isEmpty()) {
            showError(etName, tvNameError, R.string.err_name_required);
            ok = false;
        }
        if (!android.util.Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showError(etEmail, tvEmailError, R.string.err_email_invalid);
            ok = false;
        }
        if (password.length() < MIN_PASSWORD) {
            showError(etPassword, tvPasswordError, R.string.err_password_short);
            ok = false;
        }
        if (!password.equals(confirm)) {
            showError(etConfirm, tvConfirmError, R.string.err_password_mismatch);
            ok = false;
        }
        if (!ok) return;

        long id = new DatabaseHelper(this).addUser(name, email, password);
        if (id < 0) {
            showError(etEmail, tvEmailError, R.string.err_email_taken);
            return;
        }
        Prefs.setUserId(this, id);
        Toast.makeText(this, R.string.msg_account_created, Toast.LENGTH_SHORT).show();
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
        TextView[] errors = {tvNameError, tvEmailError, tvPasswordError, tvConfirmError};
        EditText[] fields = {etName, etEmail, etPassword, etConfirm};
        for (TextView t : errors) t.setVisibility(View.GONE);
        for (EditText e : fields) e.setBackgroundResource(R.drawable.bg_field);
    }
}
