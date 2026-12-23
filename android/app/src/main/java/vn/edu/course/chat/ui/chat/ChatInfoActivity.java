package vn.edu.course.chat.ui.chat;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.view.inputmethod.InputMethodManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Collections;
import java.util.List;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.inbox.ConversationTitle;

public class ChatInfoActivity extends AppCompatActivity {
    public static final String EXTRA_CONVERSATION_ID = "conversation_id";
    public static final String EXTRA_CONVERSATION_TITLE = "conversation_title";
    public static final String EXTRA_CONVERSATION_TYPE = "conversation_type";
    public static final String EXTRA_PEER_PHONE = "peer_phone";
    public static final String EXTRA_PEER_AVATAR_URL = "peer_avatar_url";

    public static final String RESULT_SCROLL_TO_MESSAGE_ID = "scroll_to_message_id";
    public static final String RESULT_REQUEST_REFRESH = "request_refresh";

    private ChatInfoViewModel viewModel;
    private MessageSearchAdapter searchAdapter;
    private View searchSection;
    private EditText searchInput;
    private ProgressBar searchProgress;
    private TextView searchEmpty;
    private RecyclerView searchResultsList;
    private TextView messageCountValue;
    private TextView mediaCountValue;
    private TextView themeValue;
    private String currentConversationId;
    private String peerPhone;
    private boolean groupConversation;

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
        peerPhone = getIntent().getStringExtra(EXTRA_PEER_PHONE);

        String displayTitle = conversationTitle == null || conversationTitle.trim().isEmpty()
                ? getString(groupConversation
                ? R.string.conversation_untitled_group
                : R.string.conversation_direct)
                : conversationTitle.trim();

        TextView avatarView = findViewById(R.id.chat_info_avatar);
        ImageView avatarImageView = findViewById(R.id.chat_info_avatar_image);
        TextView nameView = findViewById(R.id.chat_info_name);
        TextView subtitleView = findViewById(R.id.chat_info_subtitle);
        avatarView.setText(ConversationTitle.getInitials(displayTitle));
        String peerAvatarUrl = getIntent().getStringExtra(EXTRA_PEER_AVATAR_URL);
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
        searchInput = findViewById(R.id.chat_info_search_input);
        searchProgress = findViewById(R.id.chat_info_search_progress);
        searchEmpty = findViewById(R.id.chat_info_search_empty);
        searchResultsList = findViewById(R.id.chat_info_search_results);
        messageCountValue = findViewById(R.id.chat_info_message_count);
        mediaCountValue = findViewById(R.id.chat_info_media_count);
        themeValue = findViewById(R.id.chat_info_theme_value);
        updateThemeSummary();

        searchAdapter = new MessageSearchAdapter(this::selectSearchResult);
        searchResultsList.setLayoutManager(new LinearLayoutManager(this));
        searchResultsList.setAdapter(searchAdapter);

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
    }

    private void updateThemeSummary() {
        String themeId = ((ChatApp) getApplication()).getAppPreferences()
                .getChatThemeId(currentConversationId);
        ChatTheme theme = ChatTheme.fromId(themeId);
        themeValue.setText(theme.labelResId);
    }

    private void showThemePickerDialog() {
        ChatTheme[] themes = ChatTheme.values();
        String[] labels = new String[themes.length];
        String currentThemeId = ((ChatApp) getApplication()).getAppPreferences()
                .getChatThemeId(currentConversationId);
        int checkedIndex = 0;
        for (int i = 0; i < themes.length; i++) {
            labels[i] = getString(themes[i].labelResId);
            if (themes[i].id.equals(currentThemeId)) {
                checkedIndex = i;
            }
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.chat_theme_title)
                .setSingleChoiceItems(labels, checkedIndex, (dialog, which) -> {
                    dialog.dismiss();
                    ((ChatApp) getApplication()).getAppPreferences()
                            .setChatThemeId(currentConversationId, themes[which].id);
                    updateThemeSummary();
                })
                .setNegativeButton(R.string.cancel, null)
                .show();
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
        if (groupConversation || peerPhone == null || peerPhone.trim().isEmpty()) {
            Toast.makeText(this, R.string.call_voice_direct_only, Toast.LENGTH_SHORT).show();
            return;
        }
        Intent dialIntent = new Intent(
                Intent.ACTION_DIAL,
                Uri.parse("tel:" + peerPhone.trim())
        );
        startActivity(dialIntent);
    }
}
