package vn.edu.course.chat.ui.inbox;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.ui.BottomNavHelper;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.chat.ChatActivity;
import vn.edu.course.chat.ui.chat.ChatInfoActivity;
import vn.edu.course.chat.ui.profile.UserProfileActivity;

public class MainActivity extends AppCompatActivity {
    private InboxViewModel inboxViewModel;
    private ConversationAdapter conversationAdapter;
    private ProgressBar progressBar;
    private RecyclerView conversationsList;
    private TextView unreadPill;
    private TextView activeFriendsCount;
    private TextView emptyState;
    private View errorPanel;
    private View activeFriendsSection;
    private ActiveFriendAdapter activeFriendAdapter;
    private List<ConversationListItemDto> allConversations = Collections.emptyList();
    private int displayedConversationCount = 0;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBarInsets.applyTopInset(findViewById(R.id.inbox_header));

        progressBar = findViewById(R.id.inbox_progress);
        conversationsList = findViewById(R.id.conversations_list);
        unreadPill = findViewById(R.id.inbox_unread_pill);
        activeFriendsCount = findViewById(R.id.active_friends_count);
        emptyState = findViewById(R.id.inbox_empty_state);
        errorPanel = findViewById(R.id.inbox_error_panel);
        activeFriendsSection = findViewById(R.id.active_friends_section);

        conversationAdapter = new ConversationAdapter(
                this::openConversation,
                new ConversationAdapter.OnConversationSwipeActionListener() {
                    @Override
                    public void onDetailClick(ConversationListItemDto conversation) {
                        openConversationDetail(conversation);
                    }

                    @Override
                    public void onDeleteGroupClick(ConversationListItemDto conversation) {
                        confirmDeleteGroup(conversation);
                    }
                }
        );
        conversationsList.setLayoutManager(new LinearLayoutManager(this));
        conversationsList.setAdapter(conversationAdapter);
        conversationsList.addOnScrollListener(new RecyclerView.OnScrollListener() {
            @Override
            public void onScrollStateChanged(@NonNull RecyclerView recyclerView, int newState) {
                if (newState == RecyclerView.SCROLL_STATE_DRAGGING) {
                    conversationAdapter.closeOpenedItem();
                }
            }
        });

        RecyclerView activeFriendsList = findViewById(R.id.active_friends_list);
        activeFriendAdapter = new ActiveFriendAdapter(this::openConversation);
        activeFriendsList.setLayoutManager(
                new LinearLayoutManager(this, RecyclerView.HORIZONTAL, false)
        );
        activeFriendsList.setAdapter(activeFriendAdapter);
        BottomNavHelper.attach(
                this,
                findViewById(R.id.main_bottom_nav),
                R.id.nav_chats
        );

        inboxViewModel = new ViewModelProvider(this).get(InboxViewModel.class);

        EditText inboxSearchInput = findViewById(R.id.inbox_search_input);
        String savedQuery = inboxViewModel.getSearchQuery();
        if (!savedQuery.isEmpty()) {
            inboxSearchInput.setText(savedQuery);
            inboxSearchInput.setSelection(savedQuery.length());
        }
        inboxSearchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                inboxViewModel.setSearchQuery(s == null ? "" : s.toString());
                applyFilters();
                renderState();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        ChipGroup filterGroup = findViewById(R.id.inbox_filter_group);
        int initialChipId = chipIdForFilterMode(inboxViewModel.getFilterMode());
        filterGroup.check(initialChipId);
        filterGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.filter_unread_chip)) {
                inboxViewModel.setFilterMode(InboxFilter.MODE_UNREAD);
            } else if (checkedIds.contains(R.id.filter_group_chip)) {
                inboxViewModel.setFilterMode(InboxFilter.MODE_GROUP);
            } else {
                inboxViewModel.setFilterMode(InboxFilter.MODE_ALL);
            }
            applyFilters();
            renderState();
            updateFilterChipStyles(
                    checkedIds.isEmpty() ? R.id.filter_all_chip : checkedIds.get(0)
            );
        });
        updateFilterChipStyles(initialChipId);

        Button retryButton = findViewById(R.id.inbox_retry_button);
        retryButton.setOnClickListener(view -> inboxViewModel.loadConversations());
        findViewById(R.id.new_chat_button).setOnClickListener(view ->
                startActivity(new Intent(this, UserSearchActivity.class))
        );
        inboxViewModel.getLoading().observe(this, loading -> renderState());
        inboxViewModel.getConversations().observe(this, items -> {
            allConversations = items == null ? Collections.emptyList() : items;
            applyFilters();
            updateActiveFriends(allConversations);
            renderState();
        });
        inboxViewModel.getError().observe(this, error -> renderState());
        inboxViewModel.getProfileError().observe(this, error -> {
            if (error != null) {
                Toast.makeText(this, R.string.profile_load_error, Toast.LENGTH_LONG).show();
                inboxViewModel.consumeProfileError();
            }
        });
        inboxViewModel.getRealtimeError().observe(this, error -> {
            if (error != null) {
                Toast.makeText(
                        this,
                        R.string.inbox_realtime_error,
                        Toast.LENGTH_LONG
                ).show();
                inboxViewModel.consumeRealtimeError();
            }
        });
        inboxViewModel.getIncomingMessageEvent().observe(this, message -> {
            if (message != null) {
                playNotificationSoundIfEnabled();
                inboxViewModel.consumeIncomingMessageEvent();
            }
        });
        inboxViewModel.getCurrentUser().observe(this, user -> {
            if (user != null && user.id != null) {
                conversationAdapter.setCurrentUserId(user.id);
            }
        });
        inboxViewModel.getDeleteGroupSuccessRes().observe(this, messageRes -> {
            if (messageRes != null) {
                Toast.makeText(this, messageRes, Toast.LENGTH_SHORT).show();
                inboxViewModel.consumeDeleteGroupSuccess();
            }
        });
        inboxViewModel.getDeleteGroupError().observe(this, error -> {
            if (error != null) {
                Toast.makeText(
                        this,
                        R.string.conversation_delete_group_error,
                        Toast.LENGTH_LONG
                ).show();
                inboxViewModel.consumeDeleteGroupError();
            }
        });
        inboxViewModel.loadCurrentUserIfNeeded();
    }

    @Override
    protected void onStart() {
        super.onStart();
        inboxViewModel.startRealtime();
        ((ChatApp) getApplication()).getCallManager().ensureConnected();
    }

    @Override
    protected void onResume() {
        super.onResume();
        inboxViewModel.loadConversations();
    }

    @Override
    protected void onStop() {
        if (inboxViewModel != null) {
            inboxViewModel.stopRealtime();
        }
        super.onStop();
    }

    private void updateFilterChipStyles(int checkedChipId) {
        int[] chipIds = {
                R.id.filter_all_chip,
                R.id.filter_unread_chip,
                R.id.filter_group_chip
        };
        for (int chipId : chipIds) {
            Chip chip = findViewById(chipId);
            boolean checked = chipId == checkedChipId;
            chip.setChipBackgroundColor(ColorStateList.valueOf(getColor(
                    checked ? R.color.primary : R.color.surface_container_lowest
            )));
            chip.setChipStrokeColor(ColorStateList.valueOf(getColor(
                    checked ? R.color.primary : R.color.outline_variant
            )));
            chip.setTextColor(getColor(
                    checked ? R.color.on_primary : R.color.on_surface_variant
            ));
        }
    }

    private int chipIdForFilterMode(int mode) {
        if (mode == InboxFilter.MODE_UNREAD) {
            return R.id.filter_unread_chip;
        }
        if (mode == InboxFilter.MODE_GROUP) {
            return R.id.filter_group_chip;
        }
        return R.id.filter_all_chip;
    }

    private void applyFilters() {
        int totalUnread = InboxFilter.countTotalUnread(allConversations);
        unreadPill.setText(getString(R.string.inbox_unread_pill_format, totalUnread));
        unreadPill.setVisibility(totalUnread > 0 ? View.VISIBLE : View.GONE);
        List<ConversationListItemDto> filtered = InboxFilter.filter(
                allConversations,
                inboxViewModel.getFilterMode(),
                inboxViewModel.getSearchQuery(),
                getString(R.string.conversation_direct),
                getString(R.string.conversation_untitled_group)
        );
        conversationAdapter.setConversations(filtered);
        displayedConversationCount = filtered.size();
        updateEmptyStateMessage();
    }

    private void updateEmptyStateMessage() {
        String query = inboxViewModel.getSearchQuery().trim();
        int mode = inboxViewModel.getFilterMode();
        if (!query.isEmpty()) {
            emptyState.setText(R.string.inbox_empty_search);
        } else if (mode == InboxFilter.MODE_UNREAD) {
            emptyState.setText(R.string.inbox_empty_unread);
        } else if (mode == InboxFilter.MODE_GROUP) {
            emptyState.setText(R.string.inbox_empty_group);
        } else {
            emptyState.setText(R.string.inbox_empty_state);
        }
    }

    private void updateActiveFriends(List<ConversationListItemDto> conversations) {
        Map<String, ConversationListItemDto> byPeerId = new LinkedHashMap<>();
        for (ConversationListItemDto conversation : conversations) {
            if ("DIRECT".equals(conversation.type)
                    && conversation.peerUser != null
                    && conversation.peerUser.id != null) {
                byPeerId.putIfAbsent(conversation.peerUser.id, conversation);
            }
        }
        activeFriendAdapter.setConversations(new ArrayList<>(byPeerId.values()));
        activeFriendsCount.setText(
                getString(R.string.active_count_format, byPeerId.size())
        );
        activeFriendsCount.setVisibility(
                byPeerId.isEmpty() ? View.GONE : View.VISIBLE
        );
    }

    private void openConversation(ConversationListItemDto conversation) {
        Intent intent = new Intent(this, ChatActivity.class);
        intent.putExtra(ChatActivity.EXTRA_CONVERSATION_ID, conversation.id);
        intent.putExtra(ChatActivity.EXTRA_CONVERSATION_TYPE, conversation.type);
        if (conversation.peerUser != null && conversation.peerUser.id != null) {
            intent.putExtra(ChatActivity.EXTRA_PEER_USER_ID, conversation.peerUser.id);
        }
        if (conversation.peerUser != null && conversation.peerUser.phone != null) {
            intent.putExtra(ChatActivity.EXTRA_PEER_PHONE, conversation.peerUser.phone);
        }
        if (conversation.peerUser != null && conversation.peerUser.avatarUrl != null) {
            intent.putExtra(ChatActivity.EXTRA_PEER_AVATAR_URL, conversation.peerUser.avatarUrl);
        }
        intent.putExtra(
                ChatActivity.EXTRA_CONVERSATION_TITLE,
                ConversationTitle.getTitle(
                        conversation,
                        getString(R.string.conversation_direct),
                        getString(R.string.conversation_untitled_group)
                )
        );
        startActivity(intent);
    }

    private void openConversationDetail(ConversationListItemDto conversation) {
        if (conversation == null || conversation.id == null) {
            return;
        }
        Intent intent = new Intent(this, ChatInfoActivity.class);
        intent.putExtra(ChatInfoActivity.EXTRA_CONVERSATION_ID, conversation.id);
        intent.putExtra(ChatInfoActivity.EXTRA_CONVERSATION_TYPE, conversation.type);
        if (conversation.peerUser != null && conversation.peerUser.id != null) {
            intent.putExtra(ChatInfoActivity.EXTRA_PEER_USER_ID, conversation.peerUser.id);
        }
        if (conversation.peerUser != null && conversation.peerUser.phone != null) {
            intent.putExtra(ChatInfoActivity.EXTRA_PEER_PHONE, conversation.peerUser.phone);
        }
        if (conversation.peerUser != null && conversation.peerUser.avatarUrl != null) {
            intent.putExtra(
                    ChatInfoActivity.EXTRA_PEER_AVATAR_URL,
                    conversation.peerUser.avatarUrl
            );
        }
        intent.putExtra(
                ChatInfoActivity.EXTRA_CONVERSATION_TITLE,
                ConversationTitle.getTitle(
                        conversation,
                        getString(R.string.conversation_direct),
                        getString(R.string.conversation_untitled_group)
                )
        );
        startActivity(intent);
    }

    private void confirmDeleteGroup(ConversationListItemDto conversation) {
        if (conversation == null
                || conversation.id == null
                || !"GROUP".equals(conversation.type)) {
            return;
        }
        UserDto currentUser = inboxViewModel.getCurrentUser().getValue();
        boolean isOwner = currentUser == null
                || currentUser.id == null
                || currentUser.id.equals(conversation.createdBy);
        String groupName = ConversationTitle.getTitle(
                conversation,
                getString(R.string.conversation_direct),
                getString(R.string.conversation_untitled_group)
        );
        new AlertDialog.Builder(this)
                .setTitle(isOwner
                        ? R.string.conversation_delete_group_title
                        : R.string.conversation_leave_group_title)
                .setMessage(getString(
                        isOwner
                                ? R.string.conversation_delete_group_confirm
                                : R.string.conversation_leave_group_confirm,
                        groupName
                ))
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(
                        isOwner
                                ? R.string.conversation_action_delete_group
                                : R.string.conversation_action_leave_group,
                        (dialog, which) -> inboxViewModel.deleteGroup(
                                conversation.id,
                                isOwner
                                        ? R.string.conversation_group_deleted
                                        : R.string.conversation_group_left
                        )
                )
                .show();
    }

    private void playNotificationSoundIfEnabled() {
        if (!((ChatApp) getApplication()).getAppPreferences().shouldPlayNotificationSound()) {
            return;
        }
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION);
            Ringtone ringtone = RingtoneManager.getRingtone(getApplicationContext(), uri);
            if (ringtone != null) {
                ringtone.play();
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void renderState() {
        boolean loading = Boolean.TRUE.equals(inboxViewModel.getLoading().getValue());
        Throwable error = inboxViewModel.getError().getValue();
        boolean hasConversations = displayedConversationCount > 0;

        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        conversationsList.setVisibility(
                !loading && error == null && hasConversations ? View.VISIBLE : View.GONE
        );
        emptyState.setVisibility(
                !loading && error == null && !hasConversations ? View.VISIBLE : View.GONE
        );
        errorPanel.setVisibility(!loading && error != null ? View.VISIBLE : View.GONE);
        activeFriendsSection.setVisibility(
                !loading && error == null && activeFriendAdapter.getItemCount() > 0
                        ? View.VISIBLE
                        : View.GONE
        );
    }
}
