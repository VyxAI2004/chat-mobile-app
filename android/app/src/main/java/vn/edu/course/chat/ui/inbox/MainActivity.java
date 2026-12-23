package vn.edu.course.chat.ui.inbox;

import android.os.Bundle;
import android.content.Intent;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.Collections;

import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.chat.ChatActivity;
import vn.edu.course.chat.ui.profile.UserProfileActivity;

public class MainActivity extends AppCompatActivity {
    private InboxViewModel inboxViewModel;
    private ConversationAdapter conversationAdapter;
    private ProgressBar progressBar;
    private RecyclerView conversationsList;
    private MaterialButton profileButton;
    private TextView emptyState;
    private View errorPanel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);
        SystemBarInsets.applyTopInset(findViewById(R.id.inbox_header));

        progressBar = findViewById(R.id.inbox_progress);
        conversationsList = findViewById(R.id.conversations_list);
        profileButton = findViewById(R.id.profile_button);
        emptyState = findViewById(R.id.inbox_empty_state);
        errorPanel = findViewById(R.id.inbox_error_panel);

        conversationAdapter = new ConversationAdapter(this::openConversation);
        conversationsList.setLayoutManager(new LinearLayoutManager(this));
        conversationsList.setAdapter(conversationAdapter);

        Button retryButton = findViewById(R.id.inbox_retry_button);
        retryButton.setOnClickListener(view -> inboxViewModel.loadConversations());
        findViewById(R.id.new_chat_button).setOnClickListener(view ->
                startActivity(new Intent(this, UserSearchActivity.class))
        );
        profileButton.setOnClickListener(view ->
                startActivity(new Intent(this, UserProfileActivity.class))
        );

        inboxViewModel = new ViewModelProvider(this).get(InboxViewModel.class);
        inboxViewModel.getLoading().observe(this, loading -> renderState());
        inboxViewModel.getConversations().observe(this, items -> {
            conversationAdapter.setConversations(
                    items == null ? Collections.emptyList() : items
            );
            renderState();
        });
        inboxViewModel.getError().observe(this, error -> renderState());
        inboxViewModel.getCurrentUser().observe(this, user -> {
            if (user != null) {
                profileButton.setText(ConversationTitle.getInitials(user.displayName));
            }
        });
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
        inboxViewModel.loadCurrentUserIfNeeded();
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
        boolean hasConversations = inboxViewModel.getConversations().getValue() != null
                && !inboxViewModel.getConversations().getValue().isEmpty();

        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        conversationsList.setVisibility(
                !loading && error == null && hasConversations ? View.VISIBLE : View.GONE
        );
        emptyState.setVisibility(
                !loading && error == null && !hasConversations ? View.VISIBLE : View.GONE
        );
        errorPanel.setVisibility(!loading && error != null ? View.VISIBLE : View.GONE);
    }
}
