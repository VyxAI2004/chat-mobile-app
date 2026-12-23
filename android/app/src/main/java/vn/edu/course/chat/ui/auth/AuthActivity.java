package vn.edu.course.chat.ui.auth;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.ProgressBar;
import android.widget.TextView;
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
    private TextView authTitle;
    private TextView authSubtitle;
    private TextView modeToggle;
    private TextInputLayout displayNameInputLayout;
    private TextInputLayout phoneInputLayout;
    private TextInputLayout passwordInputLayout;
    private TextInputEditText displayNameInput;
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

        authTitle = findViewById(R.id.auth_title);
        authSubtitle = findViewById(R.id.auth_subtitle);
        modeToggle = findViewById(R.id.auth_mode_toggle);
        displayNameInputLayout = findViewById(R.id.display_name_input_layout);
        phoneInputLayout = findViewById(R.id.phone_input_layout);
        passwordInputLayout = findViewById(R.id.password_input_layout);
        displayNameInput = findViewById(R.id.display_name_input);
        phoneInput = findViewById(R.id.phone_input);
        passwordInput = findViewById(R.id.password_input);
        loginButton = findViewById(R.id.login_button);
        loginProgress = findViewById(R.id.login_progress);

        authViewModel = new ViewModelProvider(this).get(AuthViewModel.class);
        observeAuthState();
        loginButton.setOnClickListener(view -> submitAuth());
        modeToggle.setOnClickListener(view -> {
            clearFieldErrors();
            authViewModel.toggleRegisterMode();
        });
    }

    private void observeAuthState() {
        authViewModel.getLoading().observe(this, isLoading -> {
            boolean loading = Boolean.TRUE.equals(isLoading);
            loginButton.setEnabled(!loading);
            modeToggle.setEnabled(!loading);
            loginProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        });

        authViewModel.getRegisterMode().observe(this, this::renderMode);

        authViewModel.getLoginResult().observe(this, response -> {
            if (response == null) {
                return;
            }

            passwordInput.setText(null);
            boolean registerMode = Boolean.TRUE.equals(authViewModel.getRegisterMode().getValue());
            Toast.makeText(
                    this,
                    getString(
                            registerMode ? R.string.register_success : R.string.login_success,
                            response.user.displayName
                    ),
                    Toast.LENGTH_LONG
            ).show();
            openMainActivity();
        });

        authViewModel.getLoginError().observe(this, error -> {
            if (error != null) {
                showAuthError(error);
                authViewModel.consumeLoginError();
            }
        });
    }

    private void renderMode(Boolean isRegisterMode) {
        boolean registerMode = Boolean.TRUE.equals(isRegisterMode);
        authTitle.setText(registerMode ? R.string.register_welcome : R.string.login_welcome);
        authSubtitle.setText(registerMode ? R.string.register_subtitle : R.string.login_subtitle);
        displayNameInputLayout.setVisibility(registerMode ? View.VISIBLE : View.GONE);
        loginButton.setText(registerMode ? R.string.register : R.string.login);
        modeToggle.setText(registerMode ? R.string.login_prompt : R.string.register_prompt);
    }

    private void clearFieldErrors() {
        displayNameInputLayout.setError(null);
        phoneInputLayout.setError(null);
        passwordInputLayout.setError(null);
    }

    private void submitAuth() {
        clearFieldErrors();

        boolean registerMode = Boolean.TRUE.equals(authViewModel.getRegisterMode().getValue());
        String rawPhone = phoneInput.getText() == null
                ? ""
                : phoneInput.getText().toString().trim();
        String phone = AuthInputValidator.normalizePhone(rawPhone);
        String password = passwordInput.getText() == null
                ? ""
                : passwordInput.getText().toString();
        String displayName = displayNameInput.getText() == null
                ? ""
                : displayNameInput.getText().toString().trim();

        boolean valid = true;
        if (registerMode && !AuthInputValidator.isValidDisplayName(displayName)) {
            displayNameInputLayout.setError(getString(R.string.profile_name_required));
            valid = false;
        }
        if (phone.isEmpty()) {
            phoneInputLayout.setError(getString(R.string.phone_required));
            valid = false;
        } else if (!AuthInputValidator.isValidPhone(phone)) {
            phoneInputLayout.setError(getString(R.string.phone_invalid_format));
            valid = false;
        }
        if (password.trim().isEmpty()) {
            passwordInputLayout.setError(getString(R.string.password_required));
            valid = false;
        } else if (registerMode && !AuthInputValidator.isValidRegisterPassword(password)) {
            passwordInputLayout.setError(getString(R.string.password_too_short));
            valid = false;
        }

        if (valid) {
            if (registerMode) {
                authViewModel.register(phone, password, displayName);
            } else {
                authViewModel.login(phone, password);
            }
        }
    }

    private void showAuthError(Throwable error) {
        boolean registerMode = Boolean.TRUE.equals(authViewModel.getRegisterMode().getValue());
        if (error instanceof HttpException) {
            int statusCode = ((HttpException) error).code();
            if (statusCode == 401) {
                passwordInputLayout.setError(getString(R.string.login_invalid_credentials));
                return;
            }
            if (statusCode == 409) {
                phoneInputLayout.setError(getString(R.string.register_phone_exists));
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

        Toast.makeText(
                this,
                registerMode ? R.string.register_generic_error : R.string.login_generic_error,
                Toast.LENGTH_LONG
        ).show();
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
