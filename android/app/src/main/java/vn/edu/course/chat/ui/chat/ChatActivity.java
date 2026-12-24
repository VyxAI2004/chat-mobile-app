package vn.edu.course.chat.ui.chat;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.location.Location;
import android.location.LocationManager;
import android.media.MediaRecorder;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.GestureDetector;
import android.view.MotionEvent;
import android.view.View;
import android.view.inputmethod.EditorInfo;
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
import androidx.core.location.LocationManagerCompat;
import androidx.core.os.CancellationSignal;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;
import com.google.android.material.textfield.TextInputLayout;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import retrofit2.HttpException;
import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.ChatWebSocketClient;
import vn.edu.course.chat.ui.inbox.ConversationTitle;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.ui.SystemBarInsets;

public class ChatActivity extends AppCompatActivity {
    private static final String MESSAGE_TYPE_IMAGE = "IMAGE";
    private static final String MESSAGE_TYPE_FILE = "FILE";

    public static final String EXTRA_CONVERSATION_ID = "conversation_id";
    public static final String EXTRA_CONVERSATION_TITLE = "conversation_title";
    public static final String EXTRA_CONVERSATION_TYPE = "conversation_type";
    public static final String EXTRA_PEER_USER_ID = "peer_user_id";
    public static final String EXTRA_PEER_PHONE = "peer_phone";
    public static final String EXTRA_PEER_AVATAR_URL = "peer_avatar_url";

    private ChatViewModel chatViewModel;
    private String currentConversationId;
    private String currentConversationTitle;
    private String peerUserId;
    private String peerPhone;
    private String peerAvatarUrl;
    private boolean groupConversation;
    private MessageAdapter messageAdapter;
    private ProgressBar progressBar;
    private RecyclerView messagesList;
    private TextView emptyState;
    private TextView connectionStatus;
    private TextView chatTitleView;
    private View chatHeaderView;
    private View chatComposerView;
    private View messagesContainer;
    private ImageButton backButton;
    private MaterialButton callButton;
    private MaterialButton moreButton;
    private TextInputLayout messageInputLayout;
    private View errorPanel;
    private EditText messageInput;
    private MaterialButton sendButton;
    private MaterialButton attachmentButton;
    private MediaContentLoader mediaContentLoader;
    private ActivityResultLauncher<String> imagePicker;
    private ActivityResultLauncher<String> filePicker;
    private ActivityResultLauncher<String> audioPermissionLauncher;
    private ActivityResultLauncher<String> callAudioPermissionLauncher;
    private ActivityResultLauncher<String[]> locationPermissionLauncher;
    private ActivityResultLauncher<Intent> chatInfoLauncher;
    private MediaRecorder mediaRecorder;
    private File activeRecordingFile;
    private long recordingStartMs;
    private AlertDialog recordingDialog;
    private final Handler recordingTimerHandler = new Handler(Looper.getMainLooper());
    private Runnable recordingTimerRunnable;
    private CancellationSignal locationCancellationSignal;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_chat);
        SystemBarInsets.applyTopInset(findViewById(R.id.chat_header));
        SystemBarInsets.applyBottomInset(findViewById(R.id.chat_composer));

        String conversationId = getIntent().getStringExtra(EXTRA_CONVERSATION_ID);
        if (conversationId == null || conversationId.trim().isEmpty()) {
            finish();
            return;
        }
        currentConversationId = conversationId;
        peerUserId = getIntent().getStringExtra(EXTRA_PEER_USER_ID);
        peerPhone = getIntent().getStringExtra(EXTRA_PEER_PHONE);
        peerAvatarUrl = getIntent().getStringExtra(EXTRA_PEER_AVATAR_URL);

        chatHeaderView = findViewById(R.id.chat_header);
        chatComposerView = findViewById(R.id.chat_composer);
        messagesContainer = findViewById(R.id.chat_messages_container);
        chatTitleView = findViewById(R.id.chat_title);
        TextView title = chatTitleView;
        String conversationTitle = getIntent().getStringExtra(EXTRA_CONVERSATION_TITLE);
        boolean isGroup = "GROUP".equals(
                getIntent().getStringExtra(EXTRA_CONVERSATION_TYPE)
        );
        groupConversation = isGroup;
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
        currentConversationTitle = title.getText().toString();
        TextView chatAvatar = findViewById(R.id.chat_avatar_initials);
        ImageView chatAvatarImage = findViewById(R.id.chat_avatar_image);
        chatAvatar.setText(ConversationTitle.getInitials(title.getText().toString()));
        ((ChatApp) getApplication()).getAvatarLoader()
                .loadAvatar(peerAvatarUrl, chatAvatarImage, chatAvatar);

        backButton = findViewById(R.id.chat_back_button);
        backButton.setOnClickListener(view -> finish());
        progressBar = findViewById(R.id.chat_progress);
        messagesList = findViewById(R.id.messages_list);
        emptyState = findViewById(R.id.chat_empty_state);
        connectionStatus = findViewById(R.id.chat_connection_status);
        errorPanel = findViewById(R.id.chat_error_panel);
        messageInput = findViewById(R.id.message_input);
        sendButton = findViewById(R.id.send_message_button);
        attachmentButton = findViewById(R.id.attach_message_button);
        callButton = findViewById(R.id.chat_call_button);
        moreButton = findViewById(R.id.chat_more_button);
        callButton.setOnClickListener(view -> startVoiceCall());
        moreButton.setOnClickListener(view -> openChatInfoScreen());
        messageInputLayout = findViewById(R.id.message_input_layout);
        messageInputLayout.setEndIconOnClickListener(view -> {
            int selection = messageInput.getSelectionEnd();
            String emoji = "😊";
            messageInput.getText().replace(selection, selection, emoji);
            messageInput.setSelection(selection + emoji.length());
        });

        imagePicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        chatViewModel.sendMediaMessage(uri, MESSAGE_TYPE_IMAGE);
                    }
                }
        );
        filePicker = registerForActivityResult(
                new ActivityResultContracts.GetContent(),
                uri -> {
                    if (uri != null) {
                        chatViewModel.sendMediaMessage(uri, MESSAGE_TYPE_FILE);
                    }
                }
        );
        audioPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (Boolean.TRUE.equals(granted)) {
                        startVoiceRecordingDialog();
                    } else {
                        Toast.makeText(
                                this,
                                R.string.voice_permission_denied,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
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
        locationPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(),
                results -> {
                    boolean granted = Boolean.TRUE.equals(
                            results.get(Manifest.permission.ACCESS_FINE_LOCATION)
                    ) || Boolean.TRUE.equals(
                            results.get(Manifest.permission.ACCESS_COARSE_LOCATION)
                    );
                    if (granted) {
                        shareCurrentLocation();
                    } else {
                        Toast.makeText(
                                this,
                                R.string.location_permission_denied,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
        chatInfoLauncher = registerForActivityResult(
                new ActivityResultContracts.StartActivityForResult(),
                result -> {
                    if (result.getResultCode() != RESULT_OK || result.getData() == null) {
                        return;
                    }
                    Intent data = result.getData();
                    if (data.getBooleanExtra(ChatInfoActivity.RESULT_REQUEST_REFRESH, false)) {
                        chatViewModel.loadMessages(currentConversationId);
                    }
                    String targetMessageId = data.getStringExtra(
                            ChatInfoActivity.RESULT_SCROLL_TO_MESSAGE_ID
                    );
                    if (targetMessageId != null) {
                        int position = messageAdapter.findPositionForMessageId(targetMessageId);
                        if (position != RecyclerView.NO_POSITION) {
                            messagesList.scrollToPosition(position);
                        }
                    }
                }
        );

        mediaContentLoader = new MediaContentLoader(
                this,
                ((ChatApp) getApplication()).getApiService()
        );
        messageAdapter = new MessageAdapter(this, mediaContentLoader, isGroup);
        messageAdapter.setOnMessageLongClickListener(this::confirmRecallMessage);
        messagesList.setLayoutManager(new LinearLayoutManager(this));
        messagesList.setAdapter(messageAdapter);

        chatViewModel = new ViewModelProvider(this).get(ChatViewModel.class);
        chatViewModel.setGroupConversation(isGroup);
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
                messagesList.scrollToPosition(messageAdapter.getItemCount() - 1);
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
        chatViewModel.getIncomingMessageEvent().observe(this, message -> {
            if (message != null) {
                playNotificationSoundIfEnabled();
                chatViewModel.consumeIncomingMessageEvent();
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
            boolean isSending = Boolean.TRUE.equals(sending);
            sendButton.setIconResource(isSending
                    ? R.drawable.ic_hourglass_empty
                    : R.drawable.ic_send);
            sendButton.setContentDescription(isSending
                    ? getString(R.string.sending)
                    : getString(R.string.send_message_description));
        });
        chatViewModel.getSendError().observe(this, error -> {
            if (error != null) {
                showRequestError(error);
            }
        });
        chatViewModel.getReadError().observe(this, error -> {
            if (error != null) {
                Toast.makeText(
                        this,
                        R.string.chat_read_receipt_error,
                        Toast.LENGTH_LONG
                ).show();
                chatViewModel.consumeReadError();
            }
        });
        chatViewModel.getRecallError().observe(this, error -> {
            if (error != null) {
                Toast.makeText(
                        this,
                        R.string.message_recall_error,
                        Toast.LENGTH_LONG
                ).show();
                chatViewModel.consumeRecallError();
            }
        });

        Button retryButton = findViewById(R.id.chat_retry_button);
        retryButton.setOnClickListener(view -> chatViewModel.loadMessages(conversationId));
        sendButton.setOnClickListener(view -> sendCurrentMessage());
        attachmentButton.setOnClickListener(this::showAttachmentOptions);
        messageInput.setOnEditorActionListener((textView, actionId, event) -> {
            if (actionId == EditorInfo.IME_ACTION_SEND) {
                sendCurrentMessage();
                return true;
            }
            return false;
        });

        applyChatTheme();
        setupLongPressThemePicker();
        chatViewModel.loadMessagesIfNeeded(conversationId);
    }

    private void setupLongPressThemePicker() {
        View.OnLongClickListener openPicker = view -> {
            ChatThemePickerSheet.show(this, currentConversationId, theme -> applyChatTheme());
            return true;
        };
        messagesContainer.setOnLongClickListener(openPicker);
        emptyState.setOnLongClickListener(openPicker);

        GestureDetector gestureDetector = new GestureDetector(
                this,
                new GestureDetector.SimpleOnGestureListener() {
                    @Override
                    public void onLongPress(MotionEvent e) {
                        if (messagesList.findChildViewUnder(e.getX(), e.getY()) == null) {
                            ChatThemePickerSheet.show(
                                    ChatActivity.this,
                                    currentConversationId,
                                    theme -> applyChatTheme()
                            );
                        }
                    }
                }
        );
        messagesList.addOnItemTouchListener(new RecyclerView.SimpleOnItemTouchListener() {
            @Override
            public boolean onInterceptTouchEvent(RecyclerView rv, MotionEvent e) {
                gestureDetector.onTouchEvent(e);
                return false;
            }
        });
    }

    private void confirmRecallMessage(MessageDto message) {
        if (message == null || message.id == null || message.recalled) {
            return;
        }
        new AlertDialog.Builder(this)
                .setTitle(R.string.message_recall_confirm_title)
                .setMessage(R.string.message_recall_confirm_body)
                .setNegativeButton(R.string.cancel, null)
                .setPositiveButton(R.string.message_recall_action, (dialog, which) ->
                        chatViewModel.recallMessage(message.id))
                .show();
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (currentConversationId != null && messageAdapter != null) {
            applyChatTheme();
        }
        if (chatViewModel != null) {
            chatViewModel.refreshMessagesIfLoaded();
        }
    }

    private void applyChatTheme() {
        String themeId = ((ChatApp) getApplication()).getAppPreferences()
                .getChatThemeId(currentConversationId);
        ChatTheme theme = ChatTheme.fromId(themeId);
        messageAdapter.setChatTheme(theme);

        if (theme.isCustom()) {
            messagesContainer.setBackgroundResource(theme.backgroundDrawableResId);
            chatHeaderView.setBackgroundColor(theme.headerBackgroundColor);
            chatComposerView.setBackgroundColor(theme.composerBackgroundColor);
            chatTitleView.setTextColor(theme.primaryTextColor);
            connectionStatus.setTextColor(theme.secondaryTextColor);
            emptyState.setTextColor(theme.secondaryTextColor);
            backButton.setColorFilter(theme.primaryTextColor);
            callButton.setIconTint(ColorStateList.valueOf(theme.accentColor));
            moreButton.setIconTint(ColorStateList.valueOf(theme.accentColor));
            sendButton.setBackgroundTintList(ColorStateList.valueOf(theme.accentColor));
            attachmentButton.setIconTint(ColorStateList.valueOf(theme.accentColor));
            messageInputLayout.setBoxStrokeColor(theme.accentColor);
            messageInputLayout.setEndIconTintList(ColorStateList.valueOf(theme.accentColor));
            messageInput.setTextColor(theme.primaryTextColor);
        } else {
            int surface = ContextCompat.getColor(this, R.color.surface);
            int surfaceLowest = ContextCompat.getColor(this, R.color.surface_container_lowest);
            int primary = ContextCompat.getColor(this, R.color.primary);
            int onSurface = ContextCompat.getColor(this, R.color.on_surface);
            int onSurfaceVariant = ContextCompat.getColor(this, R.color.on_surface_variant);

            messagesContainer.setBackgroundColor(surface);
            chatHeaderView.setBackgroundColor(surfaceLowest);
            chatComposerView.setBackgroundColor(surfaceLowest);
            chatTitleView.setTextColor(onSurface);
            connectionStatus.setTextColor(onSurfaceVariant);
            emptyState.setTextColor(onSurfaceVariant);
            backButton.clearColorFilter();
            callButton.setIconTint(ColorStateList.valueOf(onSurface));
            moreButton.setIconTint(ColorStateList.valueOf(onSurface));
            sendButton.setBackgroundTintList(ColorStateList.valueOf(primary));
            attachmentButton.setIconTint(ColorStateList.valueOf(onSurfaceVariant));
            messageInputLayout.setBoxStrokeColor(primary);
            messageInputLayout.setEndIconTintList(ColorStateList.valueOf(onSurfaceVariant));
            messageInput.setTextColor(onSurface);
        }
    }

    @Override
    protected void onStart() {
        super.onStart();
        ((ChatApp) getApplication()).getCallManager().ensureConnected();
        if (chatViewModel != null) {
            chatViewModel.startRealtime();
        }
    }

    @Override
    protected void onStop() {
        cancelVoiceRecording();
        if (locationCancellationSignal != null) {
            locationCancellationSignal.cancel();
            locationCancellationSignal = null;
        }
        if (chatViewModel != null) {
            chatViewModel.stopRealtime();
        }
        super.onStop();
    }

    @Override
    protected void onDestroy() {
        cancelVoiceRecording();
        if (mediaContentLoader != null) {
            mediaContentLoader.close();
        }
        super.onDestroy();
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
                currentConversationTitle,
                peerAvatarUrl
        );
    }

    private void openChatInfoScreen() {
        Intent intent = new Intent(this, ChatInfoActivity.class);
        intent.putExtra(ChatInfoActivity.EXTRA_CONVERSATION_ID, currentConversationId);
        intent.putExtra(ChatInfoActivity.EXTRA_CONVERSATION_TITLE, currentConversationTitle);
        intent.putExtra(
                ChatInfoActivity.EXTRA_CONVERSATION_TYPE,
                groupConversation ? "GROUP" : "DIRECT"
        );
        if (peerUserId != null) {
            intent.putExtra(ChatInfoActivity.EXTRA_PEER_USER_ID, peerUserId);
        }
        if (peerPhone != null) {
            intent.putExtra(ChatInfoActivity.EXTRA_PEER_PHONE, peerPhone);
        }
        if (peerAvatarUrl != null) {
            intent.putExtra(ChatInfoActivity.EXTRA_PEER_AVATAR_URL, peerAvatarUrl);
        }
        chatInfoLauncher.launch(intent);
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

    private void showAttachmentOptions(View anchor) {
        android.widget.PopupMenu popupMenu = new android.widget.PopupMenu(this, anchor);
        popupMenu.getMenu().add(R.string.send_photo).setOnMenuItemClickListener(item -> {
            imagePicker.launch("image/*");
            return true;
        });
        popupMenu.getMenu().add(R.string.send_file).setOnMenuItemClickListener(item -> {
            filePicker.launch("*/*");
            return true;
        });
        popupMenu.getMenu().add(R.string.send_voice).setOnMenuItemClickListener(item -> {
            requestVoiceMessage();
            return true;
        });
        popupMenu.getMenu().add(R.string.send_location).setOnMenuItemClickListener(item -> {
            requestLocationShare();
            return true;
        });
        popupMenu.show();
    }

    private void requestVoiceMessage() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            startVoiceRecordingDialog();
        } else {
            audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void startVoiceRecordingDialog() {
        cancelVoiceRecording();
        try {
            File outputFile = File.createTempFile("voice-", ".m4a", getCacheDir());
            MediaRecorder recorder = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
                    ? new MediaRecorder(this)
                    : new MediaRecorder();
            recorder.setAudioSource(MediaRecorder.AudioSource.MIC);
            recorder.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4);
            recorder.setAudioEncoder(MediaRecorder.AudioEncoder.AAC);
            recorder.setAudioSamplingRate(44100);
            recorder.setAudioEncodingBitRate(96000);
            recorder.setOutputFile(outputFile.getAbsolutePath());
            recorder.prepare();
            recorder.start();

            mediaRecorder = recorder;
            activeRecordingFile = outputFile;
            recordingStartMs = SystemClock.elapsedRealtime();

            recordingDialog = new AlertDialog.Builder(this)
                    .setTitle(R.string.voice_recording_title)
                    .setMessage(getString(R.string.voice_recording_status, "0:00"))
                    .setCancelable(false)
                    .setNegativeButton(R.string.cancel, (dialog, which) -> cancelVoiceRecording())
                    .setPositiveButton(R.string.voice_stop_and_send, (dialog, which) ->
                            finishVoiceRecordingAndSend())
                    .show();

            recordingTimerRunnable = new Runnable() {
                @Override
                public void run() {
                    if (recordingDialog != null && recordingDialog.isShowing()) {
                        long elapsed = SystemClock.elapsedRealtime() - recordingStartMs;
                        recordingDialog.setMessage(getString(
                                R.string.voice_recording_status,
                                MessageAdapter.formatDurationMs(elapsed)
                        ));
                        recordingTimerHandler.postDelayed(this, 500L);
                    }
                }
            };
            recordingTimerHandler.postDelayed(recordingTimerRunnable, 500L);
        } catch (IOException | RuntimeException error) {
            cancelVoiceRecording();
            Toast.makeText(this, R.string.voice_record_error, Toast.LENGTH_LONG).show();
        }
    }

    private void finishVoiceRecordingAndSend() {
        stopRecordingTimer();
        MediaRecorder recorder = mediaRecorder;
        File outputFile = activeRecordingFile;
        long durationMs = Math.max(1000L, SystemClock.elapsedRealtime() - recordingStartMs);
        mediaRecorder = null;
        activeRecordingFile = null;
        recordingDialog = null;

        if (recorder != null) {
            try {
                recorder.stop();
            } catch (RuntimeException error) {
                recorder.release();
                if (outputFile != null) {
                    outputFile.delete();
                }
                Toast.makeText(this, R.string.voice_record_error, Toast.LENGTH_LONG).show();
                return;
            }
            recorder.release();
        }
        if (outputFile != null && outputFile.isFile() && outputFile.length() > 0) {
            chatViewModel.sendAudioMessage(outputFile, durationMs);
        } else {
            Toast.makeText(this, R.string.voice_record_error, Toast.LENGTH_LONG).show();
        }
    }

    private void cancelVoiceRecording() {
        stopRecordingTimer();
        if (recordingDialog != null) {
            recordingDialog.dismiss();
            recordingDialog = null;
        }
        if (mediaRecorder != null) {
            try {
                mediaRecorder.stop();
            } catch (RuntimeException ignored) {
            }
            mediaRecorder.release();
            mediaRecorder = null;
        }
        if (activeRecordingFile != null) {
            activeRecordingFile.delete();
            activeRecordingFile = null;
        }
    }

    private void stopRecordingTimer() {
        if (recordingTimerRunnable != null) {
            recordingTimerHandler.removeCallbacks(recordingTimerRunnable);
            recordingTimerRunnable = null;
        }
    }

    private void requestLocationShare() {
        boolean hasFine = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_FINE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;
        boolean hasCoarse = ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.ACCESS_COARSE_LOCATION
        ) == PackageManager.PERMISSION_GRANTED;
        if (hasFine || hasCoarse) {
            shareCurrentLocation();
        } else {
            locationPermissionLauncher.launch(new String[]{
                    Manifest.permission.ACCESS_FINE_LOCATION,
                    Manifest.permission.ACCESS_COARSE_LOCATION
            });
        }
    }

    @SuppressLint("MissingPermission")
    private void shareCurrentLocation() {
        LocationManager locationManager = (LocationManager) getSystemService(LOCATION_SERVICE);
        if (locationManager == null) {
            Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_LONG).show();
            return;
        }

        Location bestLocation = null;
        List<String> providers = locationManager.getProviders(true);
        for (String provider : providers) {
            Location candidate = locationManager.getLastKnownLocation(provider);
            if (candidate == null) {
                continue;
            }
            if (bestLocation == null || candidate.getAccuracy() < bestLocation.getAccuracy()) {
                bestLocation = candidate;
            }
        }
        if (bestLocation != null) {
            chatViewModel.sendLocationMessage(
                    bestLocation.getLatitude(),
                    bestLocation.getLongitude()
            );
            return;
        }

        String provider = locationManager.isProviderEnabled(LocationManager.GPS_PROVIDER)
                ? LocationManager.GPS_PROVIDER
                : (locationManager.isProviderEnabled(LocationManager.NETWORK_PROVIDER)
                ? LocationManager.NETWORK_PROVIDER
                : null);
        if (provider == null) {
            Toast.makeText(this, R.string.location_unavailable, Toast.LENGTH_LONG).show();
            return;
        }

        locationCancellationSignal = new CancellationSignal();
        LocationManagerCompat.getCurrentLocation(
                locationManager,
                provider,
                locationCancellationSignal,
                ContextCompat.getMainExecutor(this),
                location -> {
                    locationCancellationSignal = null;
                    if (location != null) {
                        chatViewModel.sendLocationMessage(
                                location.getLatitude(),
                                location.getLongitude()
                        );
                    } else {
                        Toast.makeText(
                                this,
                                R.string.location_unavailable,
                                Toast.LENGTH_LONG
                        ).show();
                    }
                }
        );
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
        attachmentButton.setEnabled(!loading && !sending);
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
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 413) {
            Toast.makeText(this, R.string.media_file_too_large, Toast.LENGTH_LONG).show();
        } else if (error instanceof HttpException
                && ((HttpException) error).code() == 415) {
            Toast.makeText(this, R.string.media_unsupported_type, Toast.LENGTH_LONG).show();
        } else if (error instanceof IllegalArgumentException) {
            Toast.makeText(this, R.string.media_unsupported_type, Toast.LENGTH_LONG).show();
        } else if (error instanceof SecurityException) {
            Toast.makeText(this, R.string.media_access_error, Toast.LENGTH_LONG).show();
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
