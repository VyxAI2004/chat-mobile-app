package vn.edu.course.chat.ui.inbox;

import android.content.Intent;
import android.os.Bundle;
import android.text.TextUtils;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.textfield.TextInputLayout;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import retrofit2.HttpException;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.ui.BottomNavHelper;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.chat.ChatActivity;

public class UserSearchActivity extends AppCompatActivity {
    private TextInputLayout phoneInputLayout;
    private TextInputLayout groupNameLayout;
    private EditText phoneInput;
    private EditText groupNameInput;
    private Button searchButton;
    private Button groupModeButton;
    private Button showRecentButton;
    private Button createGroupButton;
    private ProgressBar searchProgress;
    private RecyclerView usersList;
    private TextView title;
    private TextView phoneInstruction;
    private TextView recentLabel;
    private TextView selectedSummary;
    private TextView emptyState;
    private TextView allFriendsLabel;
    private View onlineFriendsSection;
    private View errorPanel;
    private UserSearchAdapter userAdapter;
    private UserSearchAdapter recentContactsAdapter;
    private UserSearchViewModel viewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_search);
        SystemBarInsets.applyTopInset(findViewById(R.id.user_search_header));
        BottomNavHelper.attach(
                this,
                findViewById(R.id.search_bottom_nav),
                R.id.nav_contacts
        );

        title = findViewById(R.id.user_search_title);
        phoneInputLayout = findViewById(R.id.search_phone_layout);
        groupNameLayout = findViewById(R.id.group_name_layout);
        phoneInput = findViewById(R.id.search_phone_input);
        groupNameInput = findViewById(R.id.group_name_input);
        searchButton = findViewById(R.id.search_users_button);
        groupModeButton = findViewById(R.id.group_mode_button);
        showRecentButton = findViewById(R.id.group_show_recent_button);
        createGroupButton = findViewById(R.id.group_create_button);
        searchProgress = findViewById(R.id.search_users_progress);
        usersList = findViewById(R.id.search_users_list);
        phoneInstruction = findViewById(R.id.search_phone_instruction);
        recentLabel = findViewById(R.id.group_recent_label);
        selectedSummary = findViewById(R.id.group_selected_summary);
        emptyState = findViewById(R.id.search_empty_state);
        allFriendsLabel = findViewById(R.id.all_friends_label);
        onlineFriendsSection = findViewById(R.id.online_friends_section);
        errorPanel = findViewById(R.id.search_error_panel);

        findViewById(R.id.search_back_button).setOnClickListener(view -> finish());
        userAdapter = new UserSearchAdapter(this::onUserSelected);
        usersList.setLayoutManager(new LinearLayoutManager(this));
        usersList.setAdapter(userAdapter);

        RecyclerView recentContactsList = findViewById(R.id.recent_contacts_list);
        recentContactsAdapter = new UserSearchAdapter(this::onUserSelected);
        recentContactsList.setLayoutManager(new LinearLayoutManager(this));
        recentContactsList.setAdapter(recentContactsAdapter);

        viewModel = new ViewModelProvider(this).get(UserSearchViewModel.class);
        viewModel.getGroupMode().observe(this, groupMode -> renderState());
        viewModel.getSearching().observe(this, searching -> renderState());
        viewModel.getLoadingRecentUsers().observe(this, loading -> renderState());
        viewModel.getCreatingConversation().observe(this, creating -> renderState());
        viewModel.getUsers().observe(this, users -> renderState());
        viewModel.getRecentUsers().observe(this, users -> renderState());
        viewModel.getSelectedUsers().observe(this, users -> renderState());
        viewModel.getSearchError().observe(this, error -> renderState());
        viewModel.getRecentUsersError().observe(this, error -> {
            renderState();
            if (error != null) {
                Toast.makeText(
                        this,
                        R.string.group_recent_load_error,
                        Toast.LENGTH_LONG
                ).show();
            }
        });
        viewModel.getCreateError().observe(this, error -> {
            if (error != null) {
                showRequestError(error);
            }
        });
        viewModel.getOpenConversation().observe(this, result -> {
            if (result != null) {
                openChat(result);
                viewModel.consumeOpenConversation();
            }
        });

        groupModeButton.setOnClickListener(view -> toggleGroupMode());
        searchButton.setOnClickListener(view -> searchUsers());
        showRecentButton.setOnClickListener(view -> showRecentUsers());
        createGroupButton.setOnClickListener(view -> createGroup());
        phoneInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                searchUsers();
                return true;
            }
            return false;
        });
        groupNameInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                createGroup();
                return true;
            }
            return false;
        });
        Button retryButton = findViewById(R.id.search_retry_button);
        retryButton.setOnClickListener(view -> searchUsers());
        findViewById(R.id.add_friend_button).setOnClickListener(view -> {
            phoneInput.requestFocus();
            InputMethodManager imm = (InputMethodManager) getSystemService(
                    INPUT_METHOD_SERVICE
            );
            if (imm != null) {
                imm.showSoftInput(phoneInput, InputMethodManager.SHOW_IMPLICIT);
            }
        });
        View friendRequestSection = findViewById(R.id.friend_request_section);
        Button acceptButton = findViewById(R.id.friend_request_accept_button);
        Button declineButton = findViewById(R.id.friend_request_decline_button);
        acceptButton.setOnClickListener(view -> {
            acceptButton.setText(R.string.friend_request_accepted);
            acceptButton.setEnabled(false);
            declineButton.setVisibility(View.GONE);
        });
        declineButton.setOnClickListener(view ->
                friendRequestSection.setVisibility(View.GONE));
        viewModel.loadRecentUsersIfNeeded();
    }

    private void toggleGroupMode() {
        phoneInputLayout.setError(null);
        groupNameLayout.setError(null);
        phoneInput.setText("");
        groupNameInput.setText("");
        if (Boolean.TRUE.equals(viewModel.getGroupMode().getValue())) {
            viewModel.exitGroupMode();
        } else {
            viewModel.enterGroupMode();
        }
    }

    private void searchUsers() {
        phoneInputLayout.setError(null);
        String phonePrefix = phoneInput.getText().toString()
                .trim()
                .replaceAll("[\\s.\\-]", "");
        if (!phonePrefix.matches("^\\+?[0-9]{3,15}$")) {
            phoneInputLayout.setError(getString(R.string.search_phone_invalid));
            return;
        }
        viewModel.searchUsers(phonePrefix);
    }

    private void showRecentUsers() {
        phoneInput.setText("");
        phoneInputLayout.setError(null);
        viewModel.showRecentUsers();
    }

    private void onUserSelected(UserDto user) {
        if (Boolean.TRUE.equals(viewModel.getGroupMode().getValue())) {
            viewModel.toggleSelectedUser(user);
        } else {
            viewModel.openDirectConversation(user);
        }
    }

    private void createGroup() {
        groupNameLayout.setError(null);
        String groupName = groupNameInput.getText().toString().trim();
        if (groupName.isEmpty()) {
            groupNameLayout.setError(getString(R.string.group_name_required));
            return;
        }
        viewModel.createGroup(groupName);
    }

    private void openChat(UserSearchViewModel.OpenConversation result) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_CONVERSATION_ID, result.conversationId);
        intent.putExtra(ChatActivity.EXTRA_CONVERSATION_TYPE, result.type);
        intent.putExtra(ChatActivity.EXTRA_CONVERSATION_TITLE, result.title);
        if (result.peerUserId != null) {
            intent.putExtra(ChatActivity.EXTRA_PEER_USER_ID, result.peerUserId);
        }
        if (result.peerPhone != null) {
            intent.putExtra(ChatActivity.EXTRA_PEER_PHONE, result.peerPhone);
        }
        if (result.peerAvatarUrl != null) {
            intent.putExtra(ChatActivity.EXTRA_PEER_AVATAR_URL, result.peerAvatarUrl);
        }
        startActivity(intent);
        finish();
    }

    private void renderState() {
        boolean groupMode = Boolean.TRUE.equals(viewModel.getGroupMode().getValue());
        boolean searching = Boolean.TRUE.equals(viewModel.getSearching().getValue());
        boolean loadingRecent = Boolean.TRUE.equals(
                viewModel.getLoadingRecentUsers().getValue()
        );
        boolean creating = Boolean.TRUE.equals(
                viewModel.getCreatingConversation().getValue()
        );
        boolean loading = searching || loadingRecent || creating;
        Throwable searchError = viewModel.getSearchError().getValue();
        Throwable recentError = viewModel.getRecentUsersError().getValue();
        List<UserDto> searchResults = viewModel.getUsers().getValue();
        boolean showingRecent = groupMode && searchResults == null && searchError == null;
        List<UserDto> displayedUsers = showingRecent
                ? viewModel.getRecentUsers().getValue()
                : searchResults;
        if (displayedUsers == null) {
            displayedUsers = Collections.emptyList();
        }

        List<UserDto> selectedUsers = viewModel.getSelectedUsers().getValue();
        if (selectedUsers == null) {
            selectedUsers = Collections.emptyList();
        }
        Set<String> selectedIds = new HashSet<>();
        List<String> selectedNames = new ArrayList<>();
        for (UserDto user : selectedUsers) {
            if (user.id != null) {
                selectedIds.add(user.id);
            }
            selectedNames.add(user.displayName);
        }

        title.setText(groupMode ? R.string.create_group : R.string.contacts);
        groupModeButton.setText(groupMode ? R.string.cancel : R.string.create_group);
        groupModeButton.setEnabled(!creating);
        groupNameLayout.setVisibility(groupMode ? View.VISIBLE : View.GONE);
        selectedSummary.setVisibility(groupMode ? View.VISIBLE : View.GONE);
        if (selectedUsers.isEmpty()) {
            selectedSummary.setText(R.string.group_selection_prompt);
        } else {
            selectedSummary.setText(getString(
                    R.string.group_selected_summary,
                    selectedUsers.size(),
                    TextUtils.join(", ", selectedNames)
            ));
        }
        phoneInstruction.setVisibility(View.VISIBLE);
        recentLabel.setVisibility(groupMode && showingRecent ? View.VISIBLE : View.GONE);
        showRecentButton.setVisibility(
                groupMode && !showingRecent ? View.VISIBLE : View.GONE
        );
        createGroupButton.setVisibility(groupMode ? View.VISIBLE : View.GONE);
        createGroupButton.setEnabled(groupMode && !creating && !selectedUsers.isEmpty());
        searchProgress.setVisibility(loading ? View.VISIBLE : View.GONE);
        searchButton.setEnabled(!searching && !creating);

        userAdapter.setUsers(displayedUsers);
        userAdapter.setSelectionMode(groupMode, selectedIds);

        List<UserDto> recentUsers = viewModel.getRecentUsers().getValue();
        if (recentUsers == null) {
            recentUsers = Collections.emptyList();
        }
        recentContactsAdapter.setUsers(recentUsers);
        recentContactsAdapter.setSelectionMode(false, Collections.emptySet());
        boolean showRecentContactsSection = !groupMode
                && searchResults == null
                && searchError == null
                && !loading
                && !recentUsers.isEmpty();
        onlineFriendsSection.setVisibility(showRecentContactsSection ? View.VISIBLE : View.GONE);

        boolean hasDisplayedUsers = !displayedUsers.isEmpty();
        usersList.setVisibility(!loading && searchError == null && hasDisplayedUsers
                ? View.VISIBLE
                : View.GONE);
        allFriendsLabel.setVisibility(usersList.getVisibility());
        errorPanel.setVisibility(!loading && searchError != null
                ? View.VISIBLE
                : View.GONE);

        boolean hasSearchResults = searchResults != null;
        boolean showEmptyState = !loading
                && searchError == null
                && !hasDisplayedUsers
                && (groupMode ? showingRecent || hasSearchResults : hasSearchResults);
        emptyState.setVisibility(showEmptyState ? View.VISIBLE : View.GONE);
        if (showEmptyState) {
            if (groupMode && showingRecent) {
                emptyState.setText(recentError == null
                        ? R.string.group_no_recent_people
                        : R.string.group_recent_load_error);
            } else {
                emptyState.setText(R.string.search_no_users);
            }
        }
    }

    private void showRequestError(Throwable error) {
        if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 401) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(
                    this,
                    Boolean.TRUE.equals(viewModel.getGroupMode().getValue())
                            ? R.string.group_create_error
                            : R.string.user_search_action_error,
                    Toast.LENGTH_LONG
            ).show();
        }
    }
}
