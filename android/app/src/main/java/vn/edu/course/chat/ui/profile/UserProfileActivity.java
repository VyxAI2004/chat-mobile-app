package vn.edu.course.chat.ui.profile;

import android.content.ClipData;
import android.content.ClipboardManager;
import android.content.Intent;
import android.content.res.Configuration;
import android.os.Bundle;
import android.text.InputType;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.switchmaterial.SwitchMaterial;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;

import retrofit2.HttpException;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.session.AppPreferences;
import vn.edu.course.chat.ui.AvatarLoader;
import vn.edu.course.chat.ui.BottomNavHelper;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.auth.AuthActivity;
import vn.edu.course.chat.ui.auth.AuthInputValidator;
import vn.edu.course.chat.ui.inbox.ConversationTitle;

public class UserProfileActivity extends AppCompatActivity {
    private UserProfileViewModel profileViewModel;
    private AppPreferences appPreferences;
    private TextInputLayout displayNameLayout;
    private TextInputLayout avatarUrlLayout;
    private EditText displayNameInput;
    private EditText statusInput;
    private EditText avatarUrlInput;
    private TextView phoneValue;
    private TextView identityName;
    private TextView avatarInitials;
    private ImageView avatarImage;
    private ActivityResultLauncher<String> avatarPicker;
    private TextView languageValue;
    private TextView soundValue;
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
        avatarUrlLayout = findViewById(R.id.profile_avatar_url_layout);
        displayNameInput = findViewById(R.id.profile_display_name_input);
        statusInput = findViewById(R.id.profile_status_input);
        avatarUrlInput = findViewById(R.id.profile_avatar_url_input);
        phoneValue = findViewById(R.id.profile_phone_value);
        identityName = findViewById(R.id.profile_identity_name);
        avatarInitials = findViewById(R.id.profile_avatar_initials);
        avatarImage = findViewById(R.id.profile_avatar_image);
        avatarPicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        profileViewModel.uploadAvatarImage(uri);
                    }
                }
        );
        languageValue = findViewById(R.id.settings_language_value);
        soundValue = findViewById(R.id.settings_sound_value);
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
        findViewById(R.id.profile_avatar_container).setOnClickListener(view ->
                avatarPicker.launch("image/*"));
        findViewById(R.id.settings_personal_row).setOnClickListener(view ->
                profileViewModel.toggleEditFormVisible());
        findViewById(R.id.profile_qr_button).setOnClickListener(view -> showContactCardDialog());
        findViewById(R.id.settings_password_row).setOnClickListener(view ->
                showChangePasswordDialog());
        findViewById(R.id.settings_sound_row).setOnClickListener(view ->
                showNotificationSoundDialog());
        findViewById(R.id.settings_blocked_row).setOnClickListener(view -> Toast.makeText(
                this, R.string.feature_coming_soon, Toast.LENGTH_SHORT
        ).show());

        SwitchMaterial presenceSwitch = findViewById(R.id.settings_presence_switch);
        presenceSwitch.setChecked(appPreferences.isShowActivityEnabled());
        presenceSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                appPreferences.setShowActivityEnabled(isChecked);
            }
        });

        SwitchMaterial notificationsSwitch = findViewById(R.id.settings_notifications_switch);
        notificationsSwitch.setChecked(appPreferences.isNotificationsEnabled());
        notificationsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                appPreferences.setNotificationsEnabled(isChecked);
            }
        });

        SwitchMaterial readReceiptsSwitch = findViewById(R.id.settings_read_receipts_switch);
        readReceiptsSwitch.setChecked(appPreferences.isReadReceiptsEnabled());
        readReceiptsSwitch.setOnCheckedChangeListener((buttonView, isChecked) -> {
            if (buttonView.isPressed()) {
                appPreferences.setReadReceiptsEnabled(isChecked);
            }
        });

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

        updateSoundSummary();
        updateLanguageSummary();
        findViewById(R.id.settings_language_row).setOnClickListener(view -> showLanguageDialog());

        profileViewModel.getProfile().observe(this, this::showProfile);
        profileViewModel.getLoading().observe(this, loading -> renderState());
        profileViewModel.getSaving().observe(this, saving -> renderState());
        profileViewModel.getChangingPassword().observe(this, changing -> renderState());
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
        profileViewModel.getPasswordChanged().observe(this, changed -> {
            if (Boolean.TRUE.equals(changed)) {
                Toast.makeText(this, R.string.password_change_success, Toast.LENGTH_LONG).show();
                profileViewModel.consumePasswordChanged();
            }
        });
        profileViewModel.getPasswordChangeError().observe(this, error -> {
            if (error != null) {
                showPasswordChangeError(error);
                profileViewModel.consumePasswordChangeError();
            }
        });
        profileViewModel.loadProfile();
    }

    private boolean isSystemNightMode() {
        int currentNightMode = getResources().getConfiguration().uiMode
                & Configuration.UI_MODE_NIGHT_MASK;
        return currentNightMode == Configuration.UI_MODE_NIGHT_YES;
    }

    private void updateSoundSummary() {
        boolean silent = AppPreferences.SOUND_SILENT.equals(
                appPreferences.getNotificationSoundMode()
        );
        soundValue.setText(silent ? R.string.settings_sound_silent : R.string.settings_default_value);
    }

    private void showNotificationSoundDialog() {
        String[] labels = new String[]{
                getString(R.string.settings_default_value),
                getString(R.string.settings_sound_silent)
        };
        String[] modes = new String[]{
                AppPreferences.SOUND_DEFAULT,
                AppPreferences.SOUND_SILENT
        };
        int checkedIndex = AppPreferences.SOUND_SILENT.equals(
                appPreferences.getNotificationSoundMode()
        ) ? 1 : 0;
        new AlertDialog.Builder(this)
                .setTitle(R.string.settings_notification_sound)
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
                    dialog.dismiss();
                    appPreferences.setNotificationSoundMode(modes[which]);
                    updateSoundSummary();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showContactCardDialog() {
        UserDto user = profileViewModel.getProfile().getValue();
        if (user == null) {
            return;
        }
        String phone = user.phone == null ? "" : user.phone;
        String statusLine = user.statusText != null && !user.statusText.trim().isEmpty()
                ? "\n" + user.statusText.trim()
                : "";
        String details = user.displayName + "\n" + phone + statusLine;

        new AlertDialog.Builder(this)
                .setTitle(R.string.profile_share_title)
                .setMessage(details)
                .setNeutralButton(R.string.profile_copy_phone, (dialog, which) -> {
                    ClipboardManager clipboard =
                            (ClipboardManager) getSystemService(CLIPBOARD_SERVICE);
                    if (clipboard != null && !phone.isEmpty()) {
                        clipboard.setPrimaryClip(ClipData.newPlainText("phone", phone));
                        Toast.makeText(
                                this,
                                R.string.profile_phone_copied,
                                Toast.LENGTH_SHORT
                        ).show();
                    }
                })
                .setPositiveButton(R.string.profile_share_contact, (dialog, which) -> {
                    Intent shareIntent = new Intent(Intent.ACTION_SEND);
                    shareIntent.setType("text/plain");
                    shareIntent.putExtra(
                            Intent.EXTRA_TEXT,
                            getString(R.string.profile_share_message, user.displayName, phone)
                    );
                    startActivity(Intent.createChooser(
                            shareIntent,
                            getString(R.string.profile_share_contact)
                    ));
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
    }

    private void showChangePasswordDialog() {
        int padding = Math.round(20 * getResources().getDisplayMetrics().density);
        LinearLayout container = new LinearLayout(this);
        container.setOrientation(LinearLayout.VERTICAL);
        container.setPadding(padding, padding / 2, padding, 0);

        TextInputLayout currentLayout = createPasswordField(R.string.current_password_hint);
        TextInputLayout newLayout = createPasswordField(R.string.new_password_hint);
        TextInputLayout confirmLayout = createPasswordField(R.string.confirm_password_hint);
        container.addView(currentLayout);
        container.addView(newLayout);
        container.addView(confirmLayout);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.change_password_title)
                .setView(container)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.profile_save, null)
                .create();

        dialog.setOnShowListener(d -> {
            Button positive = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(view -> {
                currentLayout.setError(null);
                newLayout.setError(null);
                confirmLayout.setError(null);

                String currentPassword = textOf(currentLayout);
                String newPassword = textOf(newLayout);
                String confirmPassword = textOf(confirmLayout);

                boolean valid = true;
                if (currentPassword.trim().isEmpty()) {
                    currentLayout.setError(getString(R.string.password_required));
                    valid = false;
                }
                if (!AuthInputValidator.isValidRegisterPassword(newPassword)) {
                    newLayout.setError(getString(R.string.password_too_short));
                    valid = false;
                }
                if (!newPassword.equals(confirmPassword)) {
                    confirmLayout.setError(getString(R.string.password_mismatch));
                    valid = false;
                }
                if (valid) {
                    dialog.dismiss();
                    profileViewModel.changePassword(currentPassword, newPassword);
                }
            });
        });
        dialog.show();
    }

    private TextInputLayout createPasswordField(int hintResId) {
        TextInputLayout layout = new TextInputLayout(this);
        layout.setHint(getString(hintResId));
        layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
        );
        params.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
        layout.setLayoutParams(params);

        TextInputEditText input = new TextInputEditText(layout.getContext());
        input.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD);
        input.setMaxLines(1);
        layout.addView(input);
        return layout;
    }

    private static String textOf(TextInputLayout layout) {
        EditText editText = layout.getEditText();
        return editText == null || editText.getText() == null
                ? ""
                : editText.getText().toString();
    }

    private void showPasswordChangeError(Throwable error) {
        if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 400) {
            Toast.makeText(this, R.string.password_change_wrong_current, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 401) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.password_change_error, Toast.LENGTH_LONG).show();
        }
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
        profileViewModel.saveProfile(displayName, statusText, avatarUrl);
    }

    private void showProfile(UserDto user) {
        if (user != null) {
            identityName.setText(user.displayName);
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
        }
        renderState();
    }

    private void renderState() {
        boolean loading = Boolean.TRUE.equals(profileViewModel.getLoading().getValue());
        boolean saving = Boolean.TRUE.equals(profileViewModel.getSaving().getValue())
                || Boolean.TRUE.equals(profileViewModel.getChangingPassword().getValue());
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
        avatarUrlInput.setEnabled(hasProfile && !saving);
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
