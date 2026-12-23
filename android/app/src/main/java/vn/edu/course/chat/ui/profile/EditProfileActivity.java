package vn.edu.course.chat.ui.profile;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;

import retrofit2.HttpException;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.ui.AvatarLoader;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.auth.AuthInputValidator;
import vn.edu.course.chat.ui.inbox.ConversationTitle;

public class EditProfileActivity extends AppCompatActivity {
    public static final String EXTRA_FOCUS_PASSWORD = "focus_password";

    private UserProfileViewModel viewModel;
    private ScrollView scrollView;
    private View errorPanel;
    private ProgressBar progressBar;
    private TextView avatarInitials;
    private ImageView avatarImage;
    private TextView phoneValue;
    private TextInputLayout displayNameLayout;
    private TextInputLayout avatarUrlLayout;
    private TextInputLayout currentPasswordLayout;
    private TextInputLayout newPasswordLayout;
    private TextInputLayout confirmPasswordLayout;
    private EditText displayNameInput;
    private EditText statusInput;
    private EditText avatarUrlInput;
    private EditText currentPasswordInput;
    private EditText newPasswordInput;
    private EditText confirmPasswordInput;
    private Button saveButton;
    private Button changePasswordButton;
    private Button retryButton;
    private ActivityResultLauncher<String> avatarPicker;
    private boolean preserveDraftInputs;
    private boolean shouldFocusPassword;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_edit_profile);
        SystemBarInsets.applyTopInset(findViewById(R.id.edit_profile_header));

        preserveDraftInputs = savedInstanceState != null;
        shouldFocusPassword = savedInstanceState == null
                && getIntent().getBooleanExtra(EXTRA_FOCUS_PASSWORD, false);

        scrollView = findViewById(R.id.edit_profile_scroll);
        errorPanel = findViewById(R.id.edit_profile_error_panel);
        progressBar = findViewById(R.id.edit_profile_progress);
        avatarInitials = findViewById(R.id.edit_profile_avatar_initials);
        avatarImage = findViewById(R.id.edit_profile_avatar_image);
        phoneValue = findViewById(R.id.edit_profile_phone_value);
        displayNameLayout = findViewById(R.id.edit_profile_display_name_layout);
        avatarUrlLayout = findViewById(R.id.edit_profile_avatar_url_layout);
        currentPasswordLayout = findViewById(R.id.edit_current_password_layout);
        newPasswordLayout = findViewById(R.id.edit_new_password_layout);
        confirmPasswordLayout = findViewById(R.id.edit_confirm_password_layout);
        displayNameInput = findViewById(R.id.edit_profile_display_name_input);
        statusInput = findViewById(R.id.edit_profile_status_input);
        avatarUrlInput = findViewById(R.id.edit_profile_avatar_url_input);
        currentPasswordInput = findViewById(R.id.edit_current_password_input);
        newPasswordInput = findViewById(R.id.edit_new_password_input);
        confirmPasswordInput = findViewById(R.id.edit_confirm_password_input);
        saveButton = findViewById(R.id.edit_profile_save_button);
        changePasswordButton = findViewById(R.id.edit_change_password_button);
        retryButton = findViewById(R.id.edit_profile_retry_button);

        viewModel = new ViewModelProvider(this).get(UserProfileViewModel.class);

        avatarPicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        viewModel.uploadAvatarImage(uri);
                    }
                }
        );

        findViewById(R.id.edit_profile_back_button).setOnClickListener(view -> finish());
        findViewById(R.id.edit_profile_avatar_container).setOnClickListener(view ->
                avatarPicker.launch("image/*"));
        saveButton.setOnClickListener(view -> saveProfile());
        changePasswordButton.setOnClickListener(view -> submitPasswordChange());
        retryButton.setOnClickListener(view -> viewModel.retryLoadProfile());

        viewModel.getProfile().observe(this, this::showProfile);
        viewModel.getLoading().observe(this, loading -> renderState());
        viewModel.getSaving().observe(this, saving -> renderState());
        viewModel.getChangingPassword().observe(this, changing -> renderState());
        viewModel.getLoadError().observe(this, error -> renderState());
        viewModel.getSaveError().observe(this, error -> {
            if (error != null) {
                showSaveError(error);
                viewModel.consumeSaveError();
            }
        });
        viewModel.getSaveCompleted().observe(this, completed -> {
            if (Boolean.TRUE.equals(completed)) {
                preserveDraftInputs = false;
                setResult(RESULT_OK);
                Toast.makeText(this, R.string.profile_saved, Toast.LENGTH_SHORT).show();
                viewModel.consumeSaveCompleted();
            }
        });
        viewModel.getPasswordChanged().observe(this, changed -> {
            if (Boolean.TRUE.equals(changed)) {
                currentPasswordInput.setText(null);
                newPasswordInput.setText(null);
                confirmPasswordInput.setText(null);
                Toast.makeText(this, R.string.password_change_success, Toast.LENGTH_LONG).show();
                viewModel.consumePasswordChanged();
            }
        });
        viewModel.getPasswordChangeError().observe(this, error -> {
            if (error != null) {
                showPasswordChangeError(error);
                viewModel.consumePasswordChangeError();
            }
        });

        viewModel.loadProfile();
    }

    private void showProfile(UserDto user) {
        if (user != null) {
            avatarInitials.setText(ConversationTitle.getInitials(user.displayName));
            ((ChatApp) getApplication()).getAvatarLoader()
                    .loadAvatar(user.avatarUrl, avatarImage, avatarInitials);
            phoneValue.setText(user.phone);
            if (!preserveDraftInputs) {
                displayNameInput.setText(user.displayName);
                statusInput.setText(user.statusText == null ? "" : user.statusText);
                avatarUrlInput.setText(user.avatarUrl == null ? "" : user.avatarUrl);
            } else {
                preserveDraftInputs = false;
            }
            if (shouldFocusPassword) {
                shouldFocusPassword = false;
                View passwordLabel = findViewById(R.id.edit_password_section_label);
                scrollView.post(() -> {
                    scrollView.smoothScrollTo(0, passwordLabel.getTop());
                    currentPasswordInput.requestFocus();
                });
            }
        }
        renderState();
    }

    private void saveProfile() {
        displayNameLayout.setError(null);
        avatarUrlLayout.setError(null);
        String displayName = displayNameInput.getText().toString().trim();
        if (displayName.isEmpty()) {
            displayNameLayout.setError(getString(R.string.profile_name_required));
            return;
        }
        String avatarUrl = avatarUrlInput.getText() == null
                ? ""
                : avatarUrlInput.getText().toString().trim();
        if (!AvatarLoader.isValidAvatarUrl(avatarUrl)) {
            avatarUrlLayout.setError(getString(R.string.profile_avatar_url_invalid));
            return;
        }
        String statusText = statusInput.getText().toString().trim();
        viewModel.saveProfile(displayName, statusText, avatarUrl);
    }

    private void submitPasswordChange() {
        currentPasswordLayout.setError(null);
        newPasswordLayout.setError(null);
        confirmPasswordLayout.setError(null);

        String currentPassword = currentPasswordInput.getText() == null
                ? ""
                : currentPasswordInput.getText().toString();
        String newPassword = newPasswordInput.getText() == null
                ? ""
                : newPasswordInput.getText().toString();
        String confirmPassword = confirmPasswordInput.getText() == null
                ? ""
                : confirmPasswordInput.getText().toString();

        boolean valid = true;
        if (currentPassword.trim().isEmpty()) {
            currentPasswordLayout.setError(getString(R.string.password_required));
            valid = false;
        }
        if (!AuthInputValidator.isValidRegisterPassword(newPassword)) {
            newPasswordLayout.setError(getString(R.string.password_too_short));
            valid = false;
        }
        if (!newPassword.equals(confirmPassword)) {
            confirmPasswordLayout.setError(getString(R.string.password_mismatch));
            valid = false;
        }
        if (valid) {
            viewModel.changePassword(currentPassword, newPassword);
        }
    }

    private void renderState() {
        boolean loading = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        boolean busy = Boolean.TRUE.equals(viewModel.getSaving().getValue())
                || Boolean.TRUE.equals(viewModel.getChangingPassword().getValue());
        boolean hasProfile = viewModel.getProfile().getValue() != null;
        boolean hasLoadError = viewModel.getLoadError().getValue() != null;

        scrollView.setVisibility(hasProfile ? View.VISIBLE : View.GONE);
        errorPanel.setVisibility(!loading && hasLoadError && !hasProfile
                ? View.VISIBLE
                : View.GONE);
        progressBar.setVisibility(loading || busy ? View.VISIBLE : View.GONE);

        boolean editable = hasProfile && !busy;
        saveButton.setEnabled(editable);
        changePasswordButton.setEnabled(editable);
        displayNameInput.setEnabled(editable);
        statusInput.setEnabled(editable);
        avatarUrlInput.setEnabled(editable);
        currentPasswordInput.setEnabled(editable);
        newPasswordInput.setEnabled(editable);
        confirmPasswordInput.setEnabled(editable);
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

    private void showPasswordChangeError(Throwable error) {
        if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 400) {
            currentPasswordLayout.setError(getString(R.string.password_change_wrong_current));
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 401) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.password_change_error, Toast.LENGTH_LONG).show();
        }
    }
}
