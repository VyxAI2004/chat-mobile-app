package vn.edu.course.chat.ui.profile;

import android.content.Intent;
import android.content.res.Configuration;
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

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;

import retrofit2.HttpException;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.session.AppPreferences;
import vn.edu.course.chat.ui.BottomNavHelper;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.auth.AuthActivity;
import vn.edu.course.chat.ui.inbox.ConversationTitle;

public class UserProfileActivity extends AppCompatActivity {
    private UserProfileViewModel profileViewModel;
    private AppPreferences appPreferences;
    private TextInputLayout displayNameLayout;
    private EditText displayNameInput;
    private EditText statusInput;
    private TextView phoneValue;
    private TextView identityName;
    private TextView avatarInitials;
    private TextView languageValue;
    private View profileForm;
    private View editForm;
    private View errorPanel;
    private ProgressBar progressBar;
    private Button saveButton;
    private Button logoutButton;
    private Button retryButton;
    private boolean preserveDraftInputs;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_profile);
        SystemBarInsets.applyTopInset(findViewById(R.id.profile_header));

        preserveDraftInputs = savedInstanceState != null;
        appPreferences = ((ChatApp) getApplication()).getAppPreferences();

        displayNameLayout = findViewById(R.id.profile_display_name_layout);
        displayNameInput = findViewById(R.id.profile_display_name_input);
        statusInput = findViewById(R.id.profile_status_input);
        phoneValue = findViewById(R.id.profile_phone_value);
        identityName = findViewById(R.id.profile_identity_name);
        avatarInitials = findViewById(R.id.profile_avatar_initials);
        languageValue = findViewById(R.id.settings_language_value);
        editForm = findViewById(R.id.profile_edit_form);
        BottomNavHelper.attach(
                this,
                findViewById(R.id.profile_bottom_nav),
                R.id.nav_profile
        );
        profileForm = findViewById(R.id.profile_form);
        errorPanel = findViewById(R.id.profile_error_panel);
        progressBar = findViewById(R.id.profile_progress);
        saveButton = findViewById(R.id.profile_save_button);
        logoutButton = findViewById(R.id.profile_logout_button);
        retryButton = findViewById(R.id.profile_retry_button);

        profileViewModel = new ViewModelProvider(this).get(UserProfileViewModel.class);

        findViewById(R.id.profile_back_button).setOnClickListener(view -> finish());
        saveButton.setOnClickListener(view -> saveProfile());
        logoutButton.setOnClickListener(view -> confirmLogout());
        retryButton.setOnClickListener(view -> profileViewModel.retryLoadProfile());
        findViewById(R.id.profile_edit_button).setOnClickListener(view ->
                profileViewModel.toggleEditFormVisible());
        findViewById(R.id.settings_personal_row).setOnClickListener(view ->
                profileViewModel.toggleEditFormVisible());

        View.OnClickListener comingSoon = view -> Toast.makeText(
                this, R.string.feature_coming_soon, Toast.LENGTH_SHORT
        ).show();
        findViewById(R.id.profile_qr_button).setOnClickListener(comingSoon);
        for (int rowId : new int[]{
                R.id.settings_password_row,
                R.id.settings_sound_row,
                R.id.settings_blocked_row
        }) {
            findViewById(rowId).setOnClickListener(comingSoon);
        }

        SwitchMaterial darkModeSwitch = findViewById(R.id.settings_dark_mode_switch);
        boolean darkModeEnabled = appPreferences.hasDarkModePreference()
                ? appPreferences.isDarkModeEnabled()
                : isSystemNightMode();
        darkModeSwitch.setChecked(darkModeEnabled);
        darkModeSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                appPreferences.setDarkModeEnabled(isChecked);
            }
        });

        updateLanguageSummary();
        findViewById(R.id.settings_language_row).setOnClickListener(view -> showLanguageDialog());

        profileViewModel.getProfile().observe(this, this::showProfile);
        profileViewModel.getLoading().observe(this, loading -> renderState());
        profileViewModel.getSaving().observe(this, saving -> renderState());
        profileViewModel.getLoadError().observe(this, error -> renderState());
        profileViewModel.getEditFormVisible().observe(this, visible -> renderState());
        profileViewModel.getSaveError().observe(this, error -> {
            if (error != null) {
                showSaveError(error);
                profileViewModel.consumeSaveError();
            }
        });
        profileViewModel.getSaveCompleted().observe(this, completed -> {
            if (Boolean.TRUE.equals(completed)) {
                preserveDraftInputs = false;
                Toast.makeText(this, R.string.profile_saved, Toast.LENGTH_SHORT).show();
                profileViewModel.consumeSaveCompleted();
            }
        });
        profileViewModel.loadProfile();
    }

    private boolean isSystemNightMode() {
        int currentNightMode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return currentNightMode == Configuration.UI_MODE_NIGHT_YES;
    }

    private void updateLanguageSummary() {
        String tag = appPreferences.getLanguageTag();
        if (AppPreferences.LANGUAGE_VI.equals(tag)) {
            languageValue.setText(R.string.language_vietnamese);
        } else if (AppPreferences.LANGUAGE_EN.equals(tag)) {
            languageValue.setText(R.string.language_english);
        } else {
            languageValue.setText(R.string.language_system);
        }
    }

    private void showLanguageDialog() {
        String[] labels = new String[]{
                getString(R.string.language_system),
                getString(R.string.language_vietnamese),
                getString(R.string.language_english)
        };
        String[] tags = new String[]{
                AppPreferences.LANGUAGE_SYSTEM,
                AppPreferences.LANGUAGE_VI,
                AppPreferences.LANGUAGE_EN
        };
        String currentTag = appPreferences.getLanguageTag();
        int checkedIndex = 0;
        for (int i = 0; i < tags.length; i++) {
            if (tags[i].equals(currentTag)) {
                checkedIndex = i;
                break;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_language)
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
                    dialog.dismiss();
                    appPreferences.setLanguageTag(tags[which]);
                    updateLanguageSummary();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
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
            identityName.setText(user.displayName);
            avatarInitials.setText(ConversationTitle.getInitials(user.displayName));
            phoneValue.setText(user.phone);
            if (!preserveDraftInputs) {
                displayNameInput.setText(user.displayName);
                statusInput.setText(user.statusText == null ? "" : user.statusText);
            } else {
                preserveDraftInputs = false;
            }
        }
        renderState();
    }

    private void renderState() {
        boolean loading = Boolean.TRUE.equals(profileViewModel.getLoading().getValue());
        boolean saving = Boolean.TRUE.equals(profileViewModel.getSaving().getValue());
        boolean editFormVisible = Boolean.TRUE.equals(
                profileViewModel.getEditFormVisible().getValue()
        );
        boolean hasProfile = profileViewModel.getProfile().getValue() != null;
        boolean hasLoadError = profileViewModel.getLoadError().getValue() != null;

        profileForm.setVisibility(hasProfile ? View.VISIBLE : View.GONE);
        editForm.setVisibility(hasProfile && editFormVisible ? View.VISIBLE : View.GONE);
        errorPanel.setVisibility(!loading && hasLoadError && !hasProfile
                ? View.VISIBLE
                : View.GONE);
        progressBar.setVisibility(loading || saving ? View.VISIBLE : View.GONE);
        saveButton.setVisibility(
                hasProfile && editFormVisible ? View.VISIBLE : View.GONE
        );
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
