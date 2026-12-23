package vn.edu.course.chat.ui.call;

import android.Manifest;
import android.content.pm.PackageManager;
import android.content.res.ColorStateList;
import android.media.AudioManager;
import android.media.Ringtone;
import android.media.RingtoneManager;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.WindowManager;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import com.google.android.material.button.MaterialButton;

import java.util.Locale;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.ui.SystemBarInsets;
import vn.edu.course.chat.ui.inbox.ConversationTitle;

public class CallActivity extends AppCompatActivity {
    private CallManager callManager;
    private TextView avatarInitials;
    private ImageView avatarImage;
    private CallRingProgressView ringProgressView;
    private TextView peerNameView;
    private TextView statusTextView;
    private View incomingControls;
    private View activeControls;
    private MaterialButton muteButton;
    private MaterialButton speakerButton;
    private Ringtone incomingRingtone;
    private final Handler handler = new Handler(Looper.getMainLooper());
    private Runnable durationRunnable;
    private Runnable ringCountdownRunnable;
    private Runnable finishRunnable;
    private ActivityResultLauncher<String> micPermissionLauncher;

    @Override
    protected void onCreate(@Nullable Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setVolumeControlStream(AudioManager.STREAM_VOICE_CALL);
        setContentView(R.layout.activity_call);
        SystemBarInsets.applyTopInset(findViewById(R.id.call_root));

        callManager = ((ChatApp) getApplication()).getCallManager();

        avatarInitials = findViewById(R.id.call_avatar_initials);
        avatarImage = findViewById(R.id.call_avatar_image);
        ringProgressView = findViewById(R.id.call_ring_progress);
        peerNameView = findViewById(R.id.call_peer_name);
        statusTextView = findViewById(R.id.call_status_text);
        incomingControls = findViewById(R.id.call_incoming_controls);
        activeControls = findViewById(R.id.call_active_controls);
        muteButton = findViewById(R.id.call_mute_button);
        speakerButton = findViewById(R.id.call_speaker_button);

        micPermissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestPermission(),
                granted -> {
                    if (Boolean.TRUE.equals(granted)) {
                        callManager.acceptIncomingCall();
                    } else {
                        Toast.makeText(
                                this,
                                R.string.voice_permission_denied,
                                Toast.LENGTH_LONG
                        ).show();
                        callManager.rejectIncomingCall();
                    }
                }
        );

        findViewById(R.id.call_accept_button).setOnClickListener(view -> acceptWithPermission());
        findViewById(R.id.call_decline_button).setOnClickListener(view ->
                callManager.rejectIncomingCall());
        findViewById(R.id.call_end_button).setOnClickListener(view ->
                callManager.endCurrentCall());
        muteButton.setOnClickListener(view -> callManager.toggleMute());
        speakerButton.setOnClickListener(view -> callManager.toggleSpeaker());

        callManager.getSession().observe(this, this::renderSession);
    }

    private void acceptWithPermission() {
        if (ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO)
                == PackageManager.PERMISSION_GRANTED) {
            callManager.acceptIncomingCall();
        } else {
            micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO);
        }
    }

    private void renderSession(CallManager.CallSession session) {
        if (session == null || session.status == CallManager.Status.IDLE) {
            stopRingtone();
            stopTimers();
            finish();
            return;
        }

        String displayName = session.peerName == null || session.peerName.trim().isEmpty()
                ? getString(R.string.conversation_direct)
                : session.peerName.trim();
        peerNameView.setText(displayName);
        avatarInitials.setText(ConversationTitle.getInitials(displayName));
        ((ChatApp) getApplication()).getAvatarLoader()
                .loadAvatar(session.peerAvatarUrl, avatarImage, avatarInitials);

        muteButton.setBackgroundTintList(ColorStateList.valueOf(
                session.muted ? 0xFFFFFFFF : 0xFF334155
        ));
        muteButton.setIconTint(ColorStateList.valueOf(
                session.muted ? 0xFF0F172A : 0xFFFFFFFF
        ));
        speakerButton.setBackgroundTintList(ColorStateList.valueOf(
                session.speakerOn ? 0xFFFFFFFF : 0xFF334155
        ));
        speakerButton.setIconTint(ColorStateList.valueOf(
                session.speakerOn ? 0xFF0F172A : 0xFFFFFFFF
        ));

        switch (session.status) {
            case INCOMING_RINGING:
                incomingControls.setVisibility(View.VISIBLE);
                activeControls.setVisibility(View.GONE);
                ringProgressView.setRingColor(0xFF22C55E);
                ringProgressView.setVisibility(View.VISIBLE);
                statusTextView.setText(R.string.call_status_incoming);
                startRingCountdown(session.ringStartedAtMs);
                startRingtone();
                break;
            case OUTGOING_RINGING:
                stopRingtone();
                incomingControls.setVisibility(View.GONE);
                activeControls.setVisibility(View.VISIBLE);
                muteButton.setEnabled(false);
                speakerButton.setEnabled(false);
                ringProgressView.setRingColor(0xFF38BDF8);
                ringProgressView.setVisibility(View.VISIBLE);
                statusTextView.setText(R.string.call_status_calling);
                startRingCountdown(session.ringStartedAtMs);
                break;
            case CONNECTED:
                stopRingtone();
                stopRingCountdown();
                ringProgressView.setVisibility(View.GONE);
                incomingControls.setVisibility(View.GONE);
                activeControls.setVisibility(View.VISIBLE);
                muteButton.setEnabled(true);
                speakerButton.setEnabled(true);
                startDurationTimer(session.connectedAtMs);
                break;
            case ENDED:
                stopRingtone();
                stopTimers();
                ringProgressView.setVisibility(View.GONE);
                incomingControls.setVisibility(View.GONE);
                activeControls.setVisibility(View.GONE);
                statusTextView.setText(endReasonText(session.endReason));
                finishRunnable = () -> {
                    callManager.resetIfEnded();
                    if (!isFinishing()) {
                        finish();
                    }
                };
                handler.postDelayed(finishRunnable, 1400L);
                break;
            default:
                break;
        }
    }

    private int endReasonText(String reason) {
        if ("busy".equals(reason)) {
            return R.string.call_status_busy;
        }
        if ("declined".equals(reason)) {
            return R.string.call_status_declined;
        }
        if ("timeout".equals(reason) || "offline".equals(reason)) {
            return R.string.call_status_no_answer;
        }
        return R.string.call_status_ended;
    }

    private void startDurationTimer(long connectedAtMs) {
        stopTimers();
        durationRunnable = new Runnable() {
            @Override
            public void run() {
                long elapsedSec = Math.max(0L, (System.currentTimeMillis() - connectedAtMs) / 1000L);
                long minutes = elapsedSec / 60L;
                long seconds = elapsedSec % 60L;
                statusTextView.setText(String.format(Locale.US, "%02d:%02d", minutes, seconds));
                handler.postDelayed(this, 1000L);
            }
        };
        handler.post(durationRunnable);
    }

    private void startRingtone() {
        if (incomingRingtone != null && incomingRingtone.isPlaying()) {
            return;
        }
        try {
            Uri uri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_RINGTONE);
            incomingRingtone = RingtoneManager.getRingtone(getApplicationContext(), uri);
            if (incomingRingtone != null) {
                incomingRingtone.play();
            }
        } catch (RuntimeException ignored) {
        }
    }

    private void stopRingtone() {
        if (incomingRingtone != null) {
            try {
                if (incomingRingtone.isPlaying()) {
                    incomingRingtone.stop();
                }
            } catch (RuntimeException ignored) {
            }
            incomingRingtone = null;
        }
    }

    private void startRingCountdown(long ringStartedAtMs) {
        stopRingCountdown();
        long startMs = ringStartedAtMs > 0L ? ringStartedAtMs : System.currentTimeMillis();
        ringCountdownRunnable = new Runnable() {
            @Override
            public void run() {
                long elapsedMs = Math.max(0L, System.currentTimeMillis() - startMs);
                long remainingMs = Math.max(0L, CallManager.RING_TIMEOUT_MS - elapsedMs);
                float fraction = (float) remainingMs / (float) CallManager.RING_TIMEOUT_MS;
                ringProgressView.setProgress(fraction);
                if (remainingMs > 0L) {
                    handler.postDelayed(this, 50L);
                }
            }
        };
        handler.post(ringCountdownRunnable);
    }

    private void stopRingCountdown() {
        if (ringCountdownRunnable != null) {
            handler.removeCallbacks(ringCountdownRunnable);
            ringCountdownRunnable = null;
        }
    }

    private void stopTimers() {
        stopRingCountdown();
        if (durationRunnable != null) {
            handler.removeCallbacks(durationRunnable);
            durationRunnable = null;
        }
        if (finishRunnable != null) {
            handler.removeCallbacks(finishRunnable);
            finishRunnable = null;
        }
    }

    @Override
    protected void onDestroy() {
        stopRingtone();
        stopTimers();
        super.onDestroy();
    }
}
