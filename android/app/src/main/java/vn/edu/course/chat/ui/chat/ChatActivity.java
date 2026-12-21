package vn.edu.course.chat.ui.chat;

import android.os.Bundle;
import android.view.View;
import android.view.inputmethod.EditorInfo;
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

import java.io.IOException;
import java.util.Collections;

import retrofit2.HttpException;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.ChatWebSocketClient;
import vn.edu.course.chat.ui.SystemBarInsets;

public class ChatActivity extends AppCompatActivity {
    public static final String EXTRA_CONVERSATION_ID = "conversation_id";
    public static final String EXTRA_CONVERSATION_TITLE = "conversation_title";
    public static final String EXTRA_CONVERSATION_TYPE = "conversation_type";

    private ChatViewModel chatViewModel;
    private MessageAdapter messageAdapter;
    private ProgressBar progressBar;
    private RecyclerView messagesList;
    private TextView emptyState;
    private TextView connectionStatus;
    private View errorPanel;
    private EditText messageInput;
    private Button sendButton;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        SystemBarInsets.applyTopInset(findViewById(R.id.chat_header));

        String conversationId = getIntent().getStringExtra(EXTRA_CONVERSATION_ID);
        if (conversationId == null || conversationId.trim().isEmpty()) {
            finish();
            return;
        }

        TextView title = findViewById(R.id.chat_title);
        String conversationTitle = getIntent().getStringExtra(EXTRA_CONVERSATION_TITLE);
        boolean isGroup = "GROUP".equals(
                getIntent().getStringExtra(EXTRA_CONVERSATION_TYPE)
        );
        if (conversationTitle == null || conversationTitle.trim().isEmpty()) {
            title.setText(isGroup
                    ? R.string.conversation_untitled_group
                    : R.string.conversation_direct);
        } else if (isGroup) {
            title.setText(getString(
                    R.string.group_title_format,
                    conversationTitle.trim()
            ));
        } else {
            title.setText(conversationTitle);
        }

        findViewById(R.id.chat_back_button).setOnClickListener(view -> finish());
        progressBar = findViewById(R.id.chat_progress);
        messagesList = findViewById(R.id.messages_list);
        emptyState = findViewById(R.id.chat_empty_state);
        connectionStatus = findViewById(R.id.chat_connection_status);
        errorPanel = findViewById(R.id.chat_error_panel);
        messageInput = findViewById(R.id.message_input);
        sendButton = findViewById(R.id.send_message_button);

        messageAdapter = new MessageAdapter();
        messagesList.setLayoutManager(new LinearLayoutManager(this));
        messagesList.setAdapter(messageAdapter);

        chatViewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        chatViewModel.getLoading().observe(this, loading -> {
            renderState();
            updateSendButtonState();
        });
        chatViewModel.getMessages().observe(this, messages -> {
            messageAdapter.setMessages(
                    messages == null ? Collections.emptyList() : messages,
                    chatViewModel.getCurrentUserId()
            );
            renderState();
            if (messages != null && !messages.isEmpty()) {
                messagesList.scrollToPosition(messages.size() - 1);
            }
        });
        chatViewModel.getError().observe(this, error -> {
            renderState();
            if (error != null) {
                showRequestError(error);
            }
        });
        chatViewModel.getRealtimeState().observe(this, this::renderRealtimeState);
        chatViewModel.getRealtimeError().observe(this, error -> {
            if (error != null) {
                Toast.makeText(this, R.string.chat_realtime_error, Toast.LENGTH_LONG).show();
                chatViewModel.consumeRealtimeError();
            }
        });
        chatViewModel.getSentMessage().observe(this, sentMessage -> {
            if (sentMessage != null) {
                if (sentMessage.text != null
                        && sentMessage.text.equals(messageInput.getText().toString().trim())) {
                    messageInput.setText("");
                }
                chatViewModel.consumeSentMessage();
            }
        });
        chatViewModel.getSending().observe(this, sending -> {
            updateSendButtonState();
            sendButton.setText(Boolean.TRUE.equals(sending)
                    ? R.string.sending
                    : R.string.send);
        });
        chatViewModel.getSendError().observe(this, error -> {
            if (error != null) {
                showRequestError(error);
            }
        });

        Button retryButton = findViewById(R.id.chat_retry_button);
        retryButton.setOnClickListener(view -> chatViewModel.loadMessages(conversationId));
        sendButton.setOnClickListener(view -> sendCurrentMessage());
        messageInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrentMessage();
                return true;
            }
            return false;
        });

        chatViewModel.loadMessagesIfNeeded(conversationId);
    }

    @Override
    protected void onStart() {
        super.onStart();
        if (chatViewModel != null) {
            chatViewModel.startRealtime();
        }
    }

    @Override
    protected void onStop() {
        if (chatViewModel != null) {
            chatViewModel.stopRealtime();
        }
        super.onStop();
    }

    private void sendCurrentMessage() {
        if (Boolean.TRUE.equals(chatViewModel.getSending().getValue())
                || Boolean.TRUE.equals(chatViewModel.getLoading().getValue())) {
            return;
        }
        String text = messageInput.getText().toString().trim();
        if (text.isEmpty()) {
            return;
        }
        chatViewModel.sendMessage(text);
    }

    private void updateSendButtonState() {
        if (sendButton == null || chatViewModel == null) {
            return;
        }
        boolean loading = Boolean.TRUE.equals(chatViewModel.getLoading().getValue());
        boolean sending = Boolean.TRUE.equals(chatViewModel.getSending().getValue());
        sendButton.setEnabled(!loading && !sending);
    }

    private void renderState() {
        if (chatViewModel == null) {
            return;
        }
        boolean loading = Boolean.TRUE.equals(chatViewModel.getLoading().getValue());
        Throwable error = chatViewModel.getError().getValue();
        boolean hasMessages = chatViewModel.getMessages().getValue() != null
                && !chatViewModel.getMessages().getValue().isEmpty();

        progressBar.setVisibility(loading ? View.VISIBLE : View.GONE);
        messagesList.setVisibility(
                !loading && error == null && hasMessages ? View.VISIBLE : View.GONE
        );
        emptyState.setVisibility(
                !loading && error == null && !hasMessages ? View.VISIBLE : View.GONE
        );
        errorPanel.setVisibility(!loading && error != null ? View.VISIBLE : View.GONE);
    }

    private void showRequestError(Throwable error) {
        if (error instanceof IOException) {
            Toast.makeText(this, R.string.login_network_error, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 401) {
            Toast.makeText(this, R.string.session_expired, Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(this, R.string.chat_request_error, Toast.LENGTH_LONG).show();
        }
    }

    private void renderRealtimeState(ChatWebSocketClient.State state) {
        if (connectionStatus == null || state == null) {
            return;
        }
        int message;
        switch (state) {
            case CONNECTED:
                message = R.string.chat_realtime_connected;
                break;
            case RECONNECTING:
                message = R.string.chat_realtime_reconnecting;
                break;
            case AUTHENTICATION_REQUIRED:
                message = R.string.chat_realtime_auth_error;
                break;
            case ERROR:
                message = R.string.chat_realtime_error;
                break;
            case PAUSED:
                message = R.string.chat_realtime_paused;
                break;
            case CONNECTING:
            default:
                message = R.string.chat_realtime_connecting;
                break;
        }
        connectionStatus.setText(message);
    }
}
