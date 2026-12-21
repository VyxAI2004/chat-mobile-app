package vn.edu.course.chat.ui.inbox;

import android.content.Intent;
import android.os.Bundle;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.ProgressBar;
import android.widget.TextView;
import android.view.View;
import android.widget.Toast;

import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import java.io.IOException;
import java.util.Collections;
import java.util.List;

import com.google.android.material.textfield.TextInputLayout;

import retrofit2.HttpException;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.UserDto;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.chat.ChatActivity;

public class UserSearchActivity extends AppCompatActivity {
    private TextInputLayout phoneInputLayout;
    private EditText phoneInput;
    private Button searchButton;
    private ProgressBar searchProgress;
    private RecyclerView usersList;
    private TextView emptyState;
    private View errorPanel;
    private UserSearchAdapter userAdapter;
    private UserSearchViewModel viewModel;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_user_search);
        SystemBarInsets.applyTopInset(findViewById(R.id.user_search_header));

        phoneInputLayout = findViewById(R.id.search_phone_layout);
        phoneInput = findViewById(R.id.search_phone_input);
        searchButton = findViewById(R.id.search_users_button);
        searchProgress = findViewById(R.id.search_users_progress);
        usersList = findViewById(R.id.search_users_list);
        emptyState = findViewById(R.id.search_empty_state);
        errorPanel = findViewById(R.id.search_error_panel);

        findViewById(R.id.search_back_button).setOnClickListener(view -> finish());
        userAdapter = new UserSearchAdapter(this::openDirectConversation);
        usersList.setLayoutManager(new LinearLayoutManager(this));
        usersList.setAdapter(userAdapter);

        viewModel = new ViewModelProvider(this).get(UserSearchViewModel.class);
        viewModel.getSearching().observe(this, searching -> renderState());
        viewModel.getUsers().observe(this, users -> {
            userAdapter.setUsers(users == null ? Collections.emptyList() : users);
            renderState();
        });
        viewModel.getSearchError().observe(this, error -> renderState());
        viewModel.getCreatingConversation().observe(this, creating -> renderState());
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

        searchButton.setOnClickListener(view -> searchUsers());
        phoneInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                searchUsers();
                return true;
            }
            return false;
        });
        Button retryButton = findViewById(R.id.search_retry_button);
        retryButton.setOnClickListener(view -> searchUsers());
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

    private void openDirectConversation(UserDto user) {
        viewModel.openDirectConversation(user);
    }

    private void openChat(UserSearchViewModel.OpenConversation result) {
        Intent intent = new Intent(
                this,
                ChatActivity.class
        );
        intent.putExtra(ChatActivity.EXTRA_CONVERSATION_ID, result.conversationId);
        intent.putExtra(ChatActivity.EXTRA_CONVERSATION_TITLE, result.title);
        startActivity(intent);
        finish();
    }

    private void renderState() {
        boolean searching = Boolean.TRUE.equals(viewModel.getSearching().getValue());
        boolean creating = Boolean.TRUE.equals(
                viewModel.getCreatingConversation().getValue()
        );
        Throwable error = viewModel.getSearchError().getValue();
        List<UserDto> users = viewModel.getUsers().getValue();
        boolean hasResults = users != null && !users.isEmpty();
        boolean hasSearched = users != null;

        searchProgress.setVisibility(searching || creating ? View.VISIBLE : View.GONE);
        searchButton.setEnabled(!searching && !creating);
        usersList.setVisibility(!searching && error == null && hasResults
                ? View.VISIBLE
                : View.GONE);
        errorPanel.setVisibility(!searching && error != null ? View.VISIBLE : View.GONE);
        emptyState.setVisibility(
                !searching && error == null && hasSearched && !hasResults
                        ? View.VISIBLE
                        : View.GONE
        );
    }

    private void showRequestError(Throwable error) {
        if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 401) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.user_search_action_error, Toast.LENGTH_LONG).show();
        }
    }
}
