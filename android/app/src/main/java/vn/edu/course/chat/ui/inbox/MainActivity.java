package vn.edu.course.chat.ui.inbox;

import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.ProgressBar;
import android.widget.TextView;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Collections;

import vn.edu.course.chat.R;

public class MainActivity extends AppCompatActivity {
    private InboxViewModel inboxViewModel;
    private ConversationAdapter conversationAdapter;
    private ProgressBar progressBar;
    private RecyclerView conversationsList;
    private TextView emptyState;
    private View errorPanel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_main);

        progressBar = findViewById(R.id.inbox_progress);
        conversationsList = findViewById(R.id.conversations_list);
        emptyState = findViewById(R.id.inbox_empty_state);
        errorPanel = findViewById(R.id.inbox_error_panel);

        conversationAdapter = new ConversationAdapter();
        conversationsList.setLayoutManager(new LinearLayoutManager(this));
        conversationsList.setAdapter(conversationAdapter);

        Button retryButton = findViewById(R.id.inbox_retry_button);
        retryButton.setOnClickListener(view -> inboxViewModel.loadConversations());

        inboxViewModel = new ViewModelProvider(this).get(InboxViewModel.class);
        inboxViewModel.getLoading().observe(this, loading -> renderState());
        inboxViewModel.getConversations().observe(this, items -> {
            conversationAdapter.setConversations(
                    items == null ? Collections.emptyList() : items
            );
            renderState();
        });
        inboxViewModel.getError().observe(this, error -> renderState());
        inboxViewModel.loadConversationsIfNeeded();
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
