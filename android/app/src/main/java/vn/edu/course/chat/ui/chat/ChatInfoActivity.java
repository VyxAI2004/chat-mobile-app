package vn.edu.course.chat.ui.chat;

import android.Manifest;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.drawable.GradientDrawable;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.LayoutInflater;
import android.view.View;
import android.view.inputmethod.EditorInfo;
import android.view.inputmethod.InputMethodManager;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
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
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.ConversationMemberDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.data.repository.ConversationRepository;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.inbox.ConversationTitle;
import vn.edu.course.chat.ui.inbox.UserSearchAdapter;

public class ChatInfoActivity extends AppCompatActivity {
    public static final String EXTRA_CONVERSATION_ID = "conversation_id";
    public static final String EXTRA_CONVERSATION_TITLE = "conversation_title";
    public static final String EXTRA_CONVERSATION_TYPE = "conversation_type";
    public static final String EXTRA_PEER_USER_ID = "peer_user_id";
    public static final String EXTRA_PEER_PHONE = "peer_phone";
    public static final String EXTRA_PEER_AVATAR_URL = "peer_avatar_url";

    public static final String RESULT_SCROLL_TO_MESSAGE_ID = "scroll_to_message_id";
    public static final String RESULT_REQUEST_REFRESH = "request_refresh";

    private ChatInfoViewModel viewModel;
    private MessageSearchAdapter searchAdapter;
    private GroupMemberAdapter memberAdapter;
    private View searchSection;
    private View membersSection;
    private TextView membersLabel;
    private ProgressBar membersProgress;
    private RecyclerView membersList;
    private EditText searchInput;
    private ProgressBar searchProgress;
    private TextView searchEmpty;
    private RecyclerView searchResultsList;
    private TextView messageCountValue;
    private TextView mediaCountValue;
    private View themeSwatch;
    private View headerView;
    private View scrollView;
    private ImageButton backButton;
    private TextView headerTitleView;
    private TextView nameView;
    private TextView subtitleView;
    private TextView sectionLabelView;
    private ImageView callIcon;
    private ImageView searchIcon;
    private ImageView refreshIcon;
    private TextView callLabel;
    private TextView searchLabel;
    private TextView refreshLabel;
    private String currentConversationId;
    private String displayTitle;
    private String peerUserId;
    private String peerPhone;
    private String peerAvatarUrl;
    private boolean groupConversation;
    private ActivityResultLauncher<String> callAudioPermissionLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat_info);
        SystemBarInsets.applyTopInset(findViewById(R.id.chat_info_header));

        String conversationId = getIntent().getStringExtra(EXTRA_CONVERSATION_ID);
        if (conversationId == null || conversationId.trim().isEmpty()) {
            finish();
            return;
        }
        currentConversationId = conversationId;
        String conversationTitle = getIntent().getStringExtra(EXTRA_CONVERSATION_TITLE);
        groupConversation = "GROUP".equals(getIntent().getStringExtra(EXTRA_CONVERSATION_TYPE));
        peerUserId = getIntent().getStringExtra(EXTRA_PEER_USER_ID);
        peerPhone = getIntent().getStringExtra(EXTRA_PEER_PHONE);
        peerAvatarUrl = getIntent().getStringExtra(EXTRA_PEER_AVATAR_URL);

        displayTitle = conversationTitle == null || conversationTitle.trim().isEmpty()
                ? getString(groupConversation
                ? R.string.conversation_untitled_group
                : R.string.conversation_direct)
                : conversationTitle.trim();

        callAudioPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (Boolean.TRUE.equals(granted)) {
                        launchInAppCall();
                    } else {
                        Toast.makeText(
                                this,
                                R.string.voice_permission_denied,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );

        headerView = findViewById(R.id.chat_info_header);
        scrollView = findViewById(R.id.chat_info_scroll);
        backButton = findViewById(R.id.chat_info_back_button);
        headerTitleView = findViewById(R.id.chat_info_header_title);
        TextView avatarView = findViewById(R.id.chat_info_avatar);
        ImageView avatarImageView = findViewById(R.id.chat_info_avatar_image);
        nameView = findViewById(R.id.chat_info_name);
        subtitleView = findViewById(R.id.chat_info_subtitle);
        sectionLabelView = findViewById(R.id.chat_info_section_label);
        callIcon = findViewById(R.id.chat_info_icon_call);
        searchIcon = findViewById(R.id.chat_info_icon_search);
        refreshIcon = findViewById(R.id.chat_info_icon_refresh);
        callLabel = findViewById(R.id.chat_info_label_call);
        searchLabel = findViewById(R.id.chat_info_label_search);
        refreshLabel = findViewById(R.id.chat_info_label_refresh);
        avatarView.setText(ConversationTitle.getInitials(displayTitle));
        ((ChatApp) getApplication()).getAvatarLoader()
                .loadAvatar(peerAvatarUrl, avatarImageView, avatarView);
        nameView.setText(displayTitle);
        if (!groupConversation && peerPhone != null && !peerPhone.trim().isEmpty()) {
            subtitleView.setText(peerPhone.trim());
        } else {
            subtitleView.setText(groupConversation
                    ? R.string.chat_type_group
                    : R.string.chat_type_direct);
        }

        searchSection = findViewById(R.id.chat_info_search_section);
        membersSection = findViewById(R.id.chat_info_members_section);
        membersLabel = findViewById(R.id.chat_info_members_label);
        membersProgress = findViewById(R.id.chat_info_members_progress);
        membersList = findViewById(R.id.chat_info_members_list);
        searchInput = findViewById(R.id.chat_info_search_input);
        searchProgress = findViewById(R.id.chat_info_search_progress);
        searchEmpty = findViewById(R.id.chat_info_search_empty);
        searchResultsList = findViewById(R.id.chat_info_search_results);
        messageCountValue = findViewById(R.id.chat_info_message_count);
        mediaCountValue = findViewById(R.id.chat_info_media_count);
        themeSwatch = findViewById(R.id.chat_info_theme_swatch);
        applyChatTheme();

        searchAdapter = new MessageSearchAdapter(this::selectSearchResult);
        searchResultsList.setLayoutManager(new LinearLayoutManager(this));
        searchResultsList.setAdapter(searchAdapter);

        memberAdapter = new GroupMemberAdapter(this::confirmRemoveMember);
        membersList.setLayoutManager(new LinearLayoutManager(this));
        membersList.setAdapter(memberAdapter);
        membersSection.setVisibility(groupConversation ? View.VISIBLE : View.GONE);
        findViewById(R.id.chat_info_add_member_button).setOnClickListener(view ->
                showAddMemberDialog());

        viewModel = new ViewModelProvider(this).get(ChatInfoViewModel.class);

        findViewById(R.id.chat_info_back_button).setOnClickListener(view -> finish());
        findViewById(R.id.chat_info_action_call).setOnClickListener(view -> startVoiceCall());
        findViewById(R.id.chat_info_action_search).setOnClickListener(view -> openSearchSection());
        findViewById(R.id.chat_info_row_theme).setOnClickListener(view -> showThemePickerDialog());
        findViewById(R.id.chat_info_row_search).setOnClickListener(view -> openSearchSection());
        findViewById(R.id.chat_info_action_refresh).setOnClickListener(view -> {
            Intent data = new Intent();
            data.putExtra(RESULT_REQUEST_REFRESH, true);
            setResult(RESULT_OK, data);
            finish();
        });

        String savedQuery = viewModel.getSearchQuery();
        if (!savedQuery.isEmpty()) {
            searchInput.setText(savedQuery);
            searchInput.setSelection(savedQuery.length());
        }
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                viewModel.setSearchQuery(s == null ? "" : s.toString());
                renderSearchResults();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });

        viewModel.getSearchExpanded().observe(this, expanded -> {
            boolean show = Boolean.TRUE.equals(expanded);
            searchSection.setVisibility(show ? View.VISIBLE : View.GONE);
            if (show) {
                renderSearchResults();
            }
        });
        viewModel.getLoading().observe(this, loading -> renderSearchResults());
        viewModel.getMessages().observe(this, loadedMessages -> {
            List<MessageDto> safeList = loadedMessages == null
                    ? Collections.emptyList()
                    : loadedMessages;
            messageCountValue.setText(String.valueOf(safeList.size()));
            mediaCountValue.setText(String.valueOf(
                    MessageSearchFilter.countSharedMedia(safeList)
            ));
            renderSearchResults();
        });

        viewModel.loadMessagesIfNeeded(conversationId);
        if (groupConversation) {
            viewModel.getMembersLoading().observe(this, loading ->
                    membersProgress.setVisibility(Boolean.TRUE.equals(loading)
                            ? View.VISIBLE
                            : View.GONE));
            viewModel.getMembers().observe(this, loadedMembers -> renderMembers());
            viewModel.getCurrentUserId().observe(this, userId -> renderMembers());
            viewModel.getMemberActionSuccessRes().observe(this, messageRes -> {
                if (messageRes != null) {
                    Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
                    viewModel.consumeMemberActionSuccess();
                }
            });
            viewModel.getMemberActionError().observe(this, error -> {
                if (error != null) {
                    showMemberActionError(error);
                    viewModel.consumeMemberActionError();
                }
            });
            viewModel.loadMembersIfNeeded(conversationId);
        }
    }

    private void applyChatTheme() {
        String themeId = ((ChatApp) getApplication()).getAppPreferences()
                .getChatThemeId(currentConversationId);
        ChatTheme theme = ChatTheme.fromId(themeId);
        updateThemeSwatch(theme);

        if (theme.isCustom()) {
            scrollView.setBackgroundResource(theme.backgroundDrawableResId);
            headerView.setBackgroundColor(theme.headerBackgroundColor);
            headerTitleView.setTextColor(theme.primaryTextColor);
            backButton.setColorFilter(theme.primaryTextColor);
            nameView.setTextColor(theme.primaryTextColor);
            subtitleView.setTextColor(theme.secondaryTextColor);
            sectionLabelView.setTextColor(theme.secondaryTextColor);
            membersLabel.setTextColor(theme.secondaryTextColor);
            callIcon.setColorFilter(theme.accentColor);
            searchIcon.setColorFilter(theme.accentColor);
            refreshIcon.setColorFilter(theme.accentColor);
            callLabel.setTextColor(theme.primaryTextColor);
            searchLabel.setTextColor(theme.primaryTextColor);
            refreshLabel.setTextColor(theme.primaryTextColor);
        } else {
            int surface = ContextCompat.getColor(this, R.color.surface);
            int surfaceLowest = ContextCompat.getColor(this, R.color.surface_container_lowest);
            int onSurface = ContextCompat.getColor(this, R.color.on_surface);
            int onSurfaceVariant = ContextCompat.getColor(this, R.color.on_surface_variant);

            scrollView.setBackgroundColor(surface);
            headerView.setBackgroundColor(surfaceLowest);
            headerTitleView.setTextColor(onSurface);
            backButton.clearColorFilter();
            nameView.setTextColor(onSurface);
            subtitleView.setTextColor(onSurfaceVariant);
            sectionLabelView.setTextColor(onSurfaceVariant);
            membersLabel.setTextColor(onSurfaceVariant);
            callIcon.clearColorFilter();
            searchIcon.clearColorFilter();
            refreshIcon.clearColorFilter();
            callLabel.setTextColor(onSurface);
            searchLabel.setTextColor(onSurface);
            refreshLabel.setTextColor(onSurface);
        }
    }

    private void updateThemeSwatch(ChatTheme theme) {
        GradientDrawable circle = new GradientDrawable();
        circle.setShape(GradientDrawable.OVAL);
        int fillColor = theme.isCustom()
                ? theme.accentColor
                : ContextCompat.getColor(this, R.color.primary);
        int strokeColor = ContextCompat.getColor(this, R.color.outline_variant);
        int strokePx = Math.max(1, Math.round(1.5f * getResources().getDisplayMetrics().density));
        circle.setColor(fillColor);
        circle.setStroke(strokePx, strokeColor);
        themeSwatch.setBackground(circle);
    }

    private void showThemePickerDialog() {
        ChatThemePickerSheet.show(this, currentConversationId, chosenTheme -> applyChatTheme());
    }

    private void openSearchSection() {
        viewModel.setSearchExpanded(true);
        searchInput.requestFocus();
        InputMethodManager imm = (InputMethodManager) getSystemService(INPUT_METHOD_SERVICE);
        if (imm != null) {
            imm.showSoftInput(searchInput, InputMethodManager.SHOW_IMPLICIT);
        }
    }

    private void renderSearchResults() {
        boolean loading = Boolean.TRUE.equals(viewModel.getLoading().getValue());
        searchProgress.setVisibility(loading ? View.VISIBLE : View.GONE);

        String query = viewModel.getSearchQuery().trim();
        if (query.isEmpty()) {
            searchAdapter.setItems(Collections.emptyList());
            searchResultsList.setVisibility(View.GONE);
            searchEmpty.setVisibility(View.GONE);
            return;
        }

        List<MessageDto> matches = MessageSearchFilter.filter(
                viewModel.getMessages().getValue(),
                query
        );
        searchAdapter.setItems(matches);
        boolean hasMatches = !matches.isEmpty();
        searchResultsList.setVisibility(!loading && hasMatches ? View.VISIBLE : View.GONE);
        searchEmpty.setVisibility(!loading && !hasMatches ? View.VISIBLE : View.GONE);
    }

    private void selectSearchResult(MessageDto message) {
        if (message == null || message.id == null) {
            return;
        }
        Intent data = new Intent();
        data.putExtra(RESULT_SCROLL_TO_MESSAGE_ID, message.id);
        setResult(RESULT_OK, data);
        finish();
    }

    private void startVoiceCall() {
        if (groupConversation || peerUserId == null || peerUserId.trim().isEmpty()) {
            Toast.makeText(this, R.string.call_voice_direct_only, Toast.LENGTH_SHORT).show();
            return;
        }
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            launchInAppCall();
        } else {
            callAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void launchInAppCall() {
        ((ChatApp) getApplication()).getCallManager().startOutgoingCall(
                this,
                currentConversationId,
                peerUserId,
                displayTitle,
                peerAvatarUrl
        );
    }

    private void renderMembers() {
        List<ConversationMemberDto> loaded = viewModel.getMembers().getValue();
        List<ConversationMemberDto> safeList = loaded == null
                ? Collections.emptyList()
                : loaded;
        membersLabel.setText(getString(R.string.group_members_count_format, safeList.size()));
        memberAdapter.setMembers(safeList, viewModel.getCurrentUserId().getValue());
    }

    private void confirmRemoveMember(ConversationMemberDto member) {
        if (member == null || member.userId == null) {
            return;
        }
        String name = member.displayName != null && !member.displayName.trim().isEmpty()
                ? member.displayName.trim()
                : (member.phone != null ? member.phone : "");
        new AlertDialog.Builder(this)
                .setTitle(R.string.group_member_remove_title)
                .setMessage(getString(R.string.group_member_remove_confirm, name))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.group_member_remove, (dialog, which) ->
                        viewModel.removeMember(
                                currentConversationId,
                                member.userId,
                                R.string.group_member_removed
                        ))
                .show();
    }

    private void showAddMemberDialog() {
        View content = LayoutInflater.from(this)
                .inflate(R.layout.dialog_add_group_member, null, false);
        TextInputLayout phoneLayout = content.findViewById(R.id.add_member_phone_layout);
        EditText phoneInput = content.findViewById(R.id.add_member_phone_input);
        Button searchButton = content.findViewById(R.id.add_member_search_button);
        ProgressBar progress = content.findViewById(R.id.add_member_progress);
        TextView emptyView = content.findViewById(R.id.add_member_empty);
        RecyclerView resultsList = content.findViewById(R.id.add_member_results);

        AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.group_member_add_title)
                .setView(content)
                .setNegativeButton(R.string.cancel, null)
                .create();

        UserSearchAdapter adapter = new UserSearchAdapter(user -> {
            if (user == null || user.id == null) {
                return;
            }
            dialog.dismiss();
            viewModel.addMember(
                    currentConversationId,
                    user.id,
                    R.string.group_member_added
            );
        });
        resultsList.setLayoutManager(new LinearLayoutManager(this));
        resultsList.setAdapter(adapter);

        Runnable doSearch = () -> {
            phoneLayout.setError(null);
            String phonePrefix = phoneInput.getText().toString()
                    .trim()
                    .replaceAll("[\\s.\\-]", "");
            if (!phonePrefix.matches("^\\+?[0-9]{3,15}$")) {
                phoneLayout.setError(getString(R.string.search_phone_invalid));
                return;
            }
            progress.setVisibility(View.VISIBLE);
            emptyView.setVisibility(View.GONE);
            resultsList.setVisibility(View.GONE);
            searchButton.setEnabled(false);

            Set<String> existingIds = new HashSet<>();
            List<ConversationMemberDto> currentMembers = viewModel.getMembers().getValue();
            if (currentMembers != null) {
                for (ConversationMemberDto m : currentMembers) {
                    if (m.userId != null) {
                        existingIds.add(m.userId);
                    }
                }
            }

            viewModel.searchUsers(phonePrefix, new ConversationRepository.UserSearchCallback() {
                @Override
                public void onSuccess(List<UserDto> users) {
                    if (!dialog.isShowing()) {
                        return;
                    }
                    progress.setVisibility(View.GONE);
                    searchButton.setEnabled(true);
                    List<UserDto> candidates = new ArrayList<>();
                    if (users != null) {
                        for (UserDto user : users) {
                            if (user.id != null && !existingIds.contains(user.id)) {
                                candidates.add(user);
                            }
                        }
                    }
                    adapter.setUsers(candidates);
                    if (candidates.isEmpty()) {
                        emptyView.setText(users != null && !users.isEmpty()
                                ? R.string.group_member_already_in_group
                                : R.string.search_no_users);
                        emptyView.setVisibility(View.VISIBLE);
                        resultsList.setVisibility(View.GONE);
                    } else {
                        emptyView.setVisibility(View.GONE);
                        resultsList.setVisibility(View.VISIBLE);
                    }
                }

                @Override
                public void onError(Throwable error) {
                    if (!dialog.isShowing()) {
                        return;
                    }
                    progress.setVisibility(View.GONE);
                    searchButton.setEnabled(true);
                    showMemberActionError(error);
                }
            });
        };

        searchButton.setOnClickListener(view -> doSearch.run());
        phoneInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                doSearch.run();
                return true;
            }
            return false;
        });

        dialog.show();
    }

    private void showMemberActionError(Throwable error) {
        if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException) {
            int code = ((HttpException) error).code();
            if (code == 401) {
                Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
            } else if (code == 403) {
                Toast.makeText(this, R.string.group_member_owner_only, Toast.LENGTH_LONG).show();
            } else {
                Toast.makeText(this, R.string.group_member_action_error, Toast.LENGTH_LONG).show();
            }
        } else {
            Toast.makeText(this, R.string.group_member_action_error, Toast.LENGTH_LONG).show();
        }
    }
}
