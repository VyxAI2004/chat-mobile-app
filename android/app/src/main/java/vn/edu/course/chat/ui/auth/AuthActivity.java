package vn.edu.course.chat.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;
import java.security.GeneralSecurityException;

import retrofit2.HttpException;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.ui.inbox.MainActivity;

public class AuthActivity extends AppCompatActivity {
    private TextInputLayout phoneInputLayout;
    private TextInputLayout passwordInputLayout;
    private TextInputEditText phoneInput;
    private TextInputEditText passwordInput;
    private MaterialButton loginButton;
    private ProgressBar loginProgress;
    private AuthViewModel authViewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        if (redirectIfSessionExists()) {
            return;
        }

        setContentView(R.layout.activity_auth);

        phoneInputLayout = findViewById(R.id.phone_input_layout);
        passwordInputLayout = findViewById(R.id.password_input_layout);
        phoneInput = findViewById(R.id.phone_input);
        passwordInput = findViewById(R.id.password_input);
        loginButton = findViewById(R.id.login_button);
        loginProgress = findViewById(R.id.login_progress);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        observeLoginState();
        loginButton.setOnClickListener(view -> submitLogin());
    }

    private void observeLoginState() {
        authViewModel.getLoading().observe(this, isLoading -> {
            boolean loading = Boolean.TRUE.equals(isLoading);
            loginButton.setEnabled(!loading);
            loginProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        });

        authViewModel.getLoginResult().observe(this, response -> {
            if (response == null) {
                return;
            }

            passwordInput.setText(null);
            Toast.makeText(
                    this,
                    getString(R.string.login_success, response.user.displayName),
                    Toast.LENGTH_LONG
            ).show();
            openMainActivity();
        });

        authViewModel.getLoginError().observe(this, error -> {
            if (error != null) {
                showLoginError(error);
            }
        });
    }

    private void submitLogin() {
        phoneInputLayout.setError(null);
        passwordInputLayout.setError(null);

        String phone = phoneInput.getText() == null
                ? ""
                : phoneInput.getText().toString().trim();
        String password = passwordInput.getText() == null
                ? ""
                : passwordInput.getText().toString();

        boolean valid = true;
        if (phone.isEmpty()) {
            phoneInputLayout.setError(getString(R.string.phone_required));
            valid = false;
        }
        if (password.trim().isEmpty()) {
            passwordInputLayout.setError(getString(R.string.password_required));
            valid = false;
        }
        if (valid) {
            authViewModel.login(phone, password);
        }
    }

    private void showLoginError(Throwable error) {
        if (error instanceof HttpException) {
            int statusCode = ((HttpException) error).code();
            if (statusCode == 401) {
                passwordInputLayout.setError(getString(R.string.login_invalid_credentials));
                return;
            }
            if (statusCode == 422) {
                phoneInputLayout.setError(getString(R.string.login_invalid_input));
                return;
            }
        } else if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
            return;
        }

        Toast.makeText(this, R.string.login_generic_error, Toast.LENGTH_LONG).show();
    }

    private boolean redirectIfSessionExists() {
        try {
            if (((ChatApp) getApplication()).hasStoredSession()) {
                openMainActivity();
                return true;
            }
        } catch (GeneralSecurityException | IOException error) {
            Toast.makeText(this, R.string.session_restore_error, Toast.LENGTH_LONG).show();
        }
        return false;
    }

    private void openMainActivity() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }
}
