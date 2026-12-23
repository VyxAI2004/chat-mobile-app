package vn.edu.course.chat.ui.inbox;

import android.os.Bundle;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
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

import com.google.android.material.button.MaterialButton;
import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.ui.BottomNavHelper;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.chat.ChatActivity;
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
    private String searchQuery = "";
    private int filterMode = 0;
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

        conversationAdapter = new ConversationAdapter(this::openConversation);
        conversationsList.setLayoutManager(new LinearLayoutManager(this));
        conversationsList.setAdapter(conversationAdapter);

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

        EditText inboxSearchInput = findViewById(R.id.inbox_search_input);
        inboxSearchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                searchQuery = s == null ? "" : s.toString();
                applyFilters();
            }

            @Override
            public void afterTextChanged(Editable s) {
            }
        });
        ChipGroup filterGroup = findViewById(R.id.inbox_filter_group);
        filterGroup.setOnCheckedStateChangeListener((group, checkedIds) -> {
            if (checkedIds.contains(R.id.filter_unread_chip)) {
                filterMode = 1;
            } else if (checkedIds.contains(R.id.filter_group_chip)) {
                filterMode = 2;
            } else {
                filterMode = 0;
            }
            applyFilters();
            updateFilterChipStyles(
                    checkedIds.isEmpty() ? R.id.filter_all_chip : checkedIds.get(0)
            );
        });
        updateFilterChipStyles(R.id.filter_all_chip);

        Button retryButton = findViewById(R.id.inbox_retry_button);
        retryButton.setOnClickListener(view -> inboxViewModel.loadConversations());
        findViewById(R.id.new_chat_button).setOnClickListener(view ->
                startActivity(new Intent(this, UserSearchActivity.class))
        );
        inboxViewModel = new ViewModelProvider(this).get(InboxViewModel.class);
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
    }

    @Override
    protected void onStart() {
        super.onStart();
        inboxViewModel.startRealtime();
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

    private void applyFilters() {
        int totalUnread = 0;
        for (ConversationListItemDto conversation : allConversations) {
            totalUnread += conversation.unreadCount;
        }
        unreadPill.setText(getString(R.string.inbox_unread_pill_format, totalUnread));
        unreadPill.setVisibility(totalUnread > 0 ? View.VISIBLE : View.GONE);
        String query = searchQuery.trim().toLowerCase(Locale.ROOT);
        List<ConversationListItemDto> filtered = new ArrayList<>();
        for (ConversationListItemDto conversation : allConversations) {
            if (filterMode == 1 && conversation.unreadCount <= 0) {
                continue;
            }
            if (filterMode == 2 && !"GROUP".equals(conversation.type)) {
                continue;
            }
            if (!query.isEmpty()) {
                String title = ConversationTitle.getTitle(
                        conversation,
                        getString(R.string.conversation_direct),
                        getString(R.string.conversation_untitled_group)
                ).toLowerCase(Locale.ROOT);
                String preview = conversation.lastMessage != null
                        && conversation.lastMessage.text != null
                        ? conversation.lastMessage.text.toLowerCase(Locale.ROOT)
                        : "";
                if (!title.contains(query) && !preview.contains(query)) {
                    continue;
                }
            }
            filtered.add(conversation);
        }
        conversationAdapter.setConversations(filtered);
        displayedConversationCount = filtered.size();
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
