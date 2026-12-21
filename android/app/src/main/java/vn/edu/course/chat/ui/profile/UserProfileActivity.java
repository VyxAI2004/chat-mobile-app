package vn.edu.course.chat.ui.profile;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;

import retrofit2.HttpException;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.ui.auth.AuthActivity;
import vn.edu.course.chat.ui.SystemBarInsets;

public class UserProfileActivity extends AppCompatActivity {
    private UserProfileViewModel profileViewModel;
    private TextInputLayout displayNameLayout;
    private EditText displayNameInput;
    private EditText statusInput;
    private TextView phoneValue;
    private View profileForm;
    private View errorPanel;
    private ProgressBar progressBar;
    private Button saveButton;
    private Button logoutButton;
    private Button retryButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profile);
        SystemBarInsets.applyTopInset(findViewById(R.id.profile_header));

        displayNameLayout = findViewById(R.id.profile_display_name_layout);
        displayNameInput = findViewById(R.id.profile_display_name_input);
        statusInput = findViewById(R.id.profile_status_input);
        phoneValue = findViewById(R.id.profile_phone_value);
        profileForm = findViewById(R.id.profile_form);
        errorPanel = findViewById(R.id.profile_error_panel);
        progressBar = findViewById(R.id.profile_progress);
        saveButton = findViewById(R.id.profile_save_button);
        logoutButton = findViewById(R.id.profile_logout_button);
        retryButton = findViewById(R.id.profile_retry_button);

        findViewById(R.id.profile_back_button).setOnClickListener(view -> finish());
        saveButton.setOnClickListener(view -> saveProfile());
        logoutButton.setOnClickListener(view -> confirmLogout());
        retryButton.setOnClickListener(view -> profileViewModel.retryLoadProfile());

        profileViewModel = new ViewModelProvider(this).get(UserProfileViewModel.class);
        profileViewModel.getProfile().observe(this, this::showProfile);
        profileViewModel.getLoading().observe(this, loading -> renderState());
        profileViewModel.getSaving().observe(this, saving -> renderState());
        profileViewModel.getLoadError().observe(this, error -> renderState());
        profileViewModel.getSaveError().observe(this, error -> {
            if (error != null) {
                showSaveError(error);
                profileViewModel.consumeSaveError();
            }
        });
        profileViewModel.getSaveCompleted().observe(this, completed -> {
            if (Boolean.TRUE.equals(completed)) {
                Toast.makeText(this, R.string.profile_saved, Toast.LENGTH_SHORT).show();
                profileViewModel.consumeSaveCompleted();
            }
        });
        profileViewModel.loadProfile();
    }

    private void saveProfile() {
        displayNameLayout.setError(null);
        String displayName = displayNameInput.getText().toString().trim();
        if (displayName.isEmpty()) {
            displayNameLayout.setError(getString(R.string.profile_name_required));
            return;
        }
        String statusText = statusInput.getText().toString().trim();
        profileViewModel.saveProfile(displayName, statusText);
    }

    private void showProfile(UserDto user) {
        if (user != null) {
            phoneValue.setText(user.phone);
            displayNameInput.setText(user.displayName);
            statusInput.setText(user.statusText == null ? "" : user.statusText);
        }
        renderState();
    }

    private void renderState() {
        boolean loading = Boolean.TRUE.equals(profileViewModel.getLoading().getValue());
        boolean saving = Boolean.TRUE.equals(profileViewModel.getSaving().getValue());
        boolean hasProfile = profileViewModel.getProfile().getValue() != null;
        boolean hasLoadError = profileViewModel.getLoadError().getValue() != null;

        profileForm.setVisibility(hasProfile ? View.VISIBLE : View.GONE);
        errorPanel.setVisibility(!loading && hasLoadError && !hasProfile
                ? View.VISIBLE
                : View.GONE);
        progressBar.setVisibility(loading || saving ? View.VISIBLE : View.GONE);
        saveButton.setVisibility(hasProfile ? View.VISIBLE : View.GONE);
        saveButton.setEnabled(hasProfile && !saving);
        logoutButton.setEnabled(!saving);
        displayNameInput.setEnabled(hasProfile && !saving);
        statusInput.setEnabled(hasProfile && !saving);
        retryButton.setEnabled(!loading);
    }

    private void showSaveError(Throwable error) {
        if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 401) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.profile_update_error, Toast.LENGTH_LONG).show();
        }
    }

    private void confirmLogout() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.logout_confirmation_title)
                .setMessage(R.string.logout_confirmation_message)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.logout, (dialog, which) -> logout())
                .show();
    }

    private void logout() {
        try {
            ((ChatApp) getApplication()).getTokenStore().clearAccessToken();
        } catch (IOException error) {
            Toast.makeText(this, R.string.logout_failed, Toast.LENGTH_LONG).show();
            return;
        }

        Intent intent = new Intent(this, AuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }
}
