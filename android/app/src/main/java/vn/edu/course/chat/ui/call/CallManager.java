package vn.edu.course.chat.ui.call;

import android.content.Context;
import android.content.Intent;
import android.os.Handler;
import android.os.Looper;

import androidx.lifecycle.LiveData;
import androidx.lifecycle.MutableLiveData;

import java.util.UUID;

import vn.edu.course.chat.BuildConfig;
import vn.edu.course.chat.data.remote.ChatWebSocketClient;
import vn.edu.course.chat.data.remote.dto.CallSignalDto;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.data.remote.dto.ReceiptUpdatedEventDto;
import vn.edu.course.chat.data.repository.ConversationRepository;
import vn.edu.course.chat.session.TokenStore;

public final class CallManager {
    public static final long RING_TIMEOUT_MS = 60_000L;

    public enum Status {
        IDLE,
        OUTGOING_RINGING,
        INCOMING_RINGING,
        CONNECTED,
        ENDED
    }

    public static final class CallSession {
        public final Status status;
        public final String callId;
        public final String conversationId;
        public final String peerUserId;
        public final String peerName;
        public final String peerAvatarUrl;
        public final long ringStartedAtMs;
        public final long connectedAtMs;
        public final boolean muted;
        public final boolean speakerOn;
        public final boolean outgoing;
        public final String endReason;

        public CallSession(
                Status status,
                String callId,
                String conversationId,
                String peerUserId,
                String peerName,
                String peerAvatarUrl,
                long ringStartedAtMs,
                long connectedAtMs,
                boolean muted,
                boolean speakerOn,
                boolean outgoing,
                String endReason
        ) {
            this.status = status;
            this.callId = callId;
            this.conversationId = conversationId;
            this.peerUserId = peerUserId;
            this.peerName = peerName;
            this.peerAvatarUrl = peerAvatarUrl;
            this.ringStartedAtMs = ringStartedAtMs;
            this.connectedAtMs = connectedAtMs;
            this.muted = muted;
            this.speakerOn = speakerOn;
            this.outgoing = outgoing;
            this.endReason = endReason;
        }

        public static CallSession idle() {
            return new CallSession(
                    Status.IDLE, null, null, null, null, null, 0L, 0L, false, false, false, null
            );
        }
    }

    private final Context appContext;
    private final TokenStore tokenStore;
    private final ConversationRepository conversationRepository;
    private final VoiceCallEngine voiceEngine;
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final MutableLiveData<CallSession> session = new MutableLiveData<>(CallSession.idle());
    private ChatWebSocketClient webSocketClient;
    private Runnable timeoutRunnable;
    private boolean socketConnected;
    private CallSignalDto pendingInviteSignal;

    public CallManager(
            Context context,
            TokenStore tokenStore,
            ConversationRepository conversationRepository
    ) {
        this.appContext = context.getApplicationContext();
        this.tokenStore = tokenStore;
        this.conversationRepository = conversationRepository;
        this.voiceEngine = new VoiceCallEngine(appContext);
    }

    public LiveData<CallSession> getSession() {
        return session;
    }

    public void ensureConnected() {
        if (webSocketClient == null) {
            webSocketClient = new ChatWebSocketClient(
                    BuildConfig.BASE_URL,
                    tokenStore,
                    new ChatWebSocketClient.Listener() {
                        @Override
                        public void onStateChanged(ChatWebSocketClient.State state) {
                            socketConnected = state == ChatWebSocketClient.State.CONNECTED;
                            if (socketConnected && pendingInviteSignal != null) {
                                CallSignalDto signal = pendingInviteSignal;
                                pendingInviteSignal = null;
                                webSocketClient.sendJson(signal);
                            }
                        }

                        @Override
                        public void onMessage(MessageDto message) {
                        }

                        @Override
                        public void onReceiptUpdated(ReceiptUpdatedEventDto receipt) {
                        }

                        @Override
                        public void onCallSignal(CallSignalDto signal) {
                            handleIncomingSignal(signal);
                        }

                        @Override
                        public void onCallAudio(CallSignalDto signal) {
                            CallSession current = session.getValue();
                            if (current != null
                                    && current.status == Status.CONNECTED
                                    && signal.callId != null
                                    && signal.callId.equals(current.callId)) {
                                voiceEngine.enqueueIncomingBase64Audio(signal.data);
                            }
                        }

                        @Override
                        public void onReconnected() {
                        }

                        @Override
                        public void onError(Throwable error) {
                        }
                    }
            );
        }
        webSocketClient.start();
    }

    public void stopSession() {
        endCallInternal("ended", false);
        socketConnected = false;
        pendingInviteSignal = null;
        if (webSocketClient != null) {
            webSocketClient.stop();
        }
    }

    public void startOutgoingCall(
            Context context,
            String conversationId,
            String peerUserId,
            String peerName,
            String peerAvatarUrl
    ) {
        ensureConnected();
        String callId = UUID.randomUUID().toString();
        CallSession outgoing = new CallSession(
                Status.OUTGOING_RINGING,
                callId,
                conversationId,
                peerUserId,
                peerName,
                peerAvatarUrl,
                System.currentTimeMillis(),
                0L,
                false,
                false,
                true,
                null
        );
        session.setValue(outgoing);
        scheduleRingTimeout(callId);

        CallSignalDto invite = CallSignalDto.invite(callId, conversationId, peerUserId);
        if (socketConnected && webSocketClient != null) {
            webSocketClient.sendJson(invite);
        } else {
            pendingInviteSignal = invite;
        }

        Intent intent = new Intent(context, CallActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        context.startActivity(intent);
    }

    public void acceptIncomingCall() {
        CallSession current = session.getValue();
        if (current == null || current.status != Status.INCOMING_RINGING) {
            return;
        }
        cancelRingTimeout();
        if (webSocketClient != null) {
            webSocketClient.sendJson(CallSignalDto.accept(current.callId));
        }
        enterConnectedState(current);
    }

    public void rejectIncomingCall() {
        CallSession current = session.getValue();
        if (current == null || current.status != Status.INCOMING_RINGING) {
            return;
        }
        cancelRingTimeout();
        if (webSocketClient != null) {
            webSocketClient.sendJson(CallSignalDto.reject(current.callId, "declined"));
        }
        endCallInternal("declined", false);
    }

    public void endCurrentCall() {
        endCallInternal("ended", true);
    }

    public void toggleMute() {
        CallSession current = session.getValue();
        if (current == null || current.status != Status.CONNECTED) {
            return;
        }
        boolean nextMuted = !current.muted;
        voiceEngine.setMuted(nextMuted);
        session.setValue(new CallSession(
                current.status,
                current.callId,
                current.conversationId,
                current.peerUserId,
                current.peerName,
                current.peerAvatarUrl,
                current.ringStartedAtMs,
                current.connectedAtMs,
                nextMuted,
                current.speakerOn,
                current.outgoing,
                null
        ));
    }

    public void toggleSpeaker() {
        CallSession current = session.getValue();
        if (current == null || current.status != Status.CONNECTED) {
            return;
        }
        boolean nextSpeaker = !current.speakerOn;
        voiceEngine.setSpeakerphoneOn(nextSpeaker);
        session.setValue(new CallSession(
                current.status,
                current.callId,
                current.conversationId,
                current.peerUserId,
                current.peerName,
                current.peerAvatarUrl,
                current.ringStartedAtMs,
                current.connectedAtMs,
                current.muted,
                nextSpeaker,
                current.outgoing,
                null
        ));
    }

    public void resetIfEnded() {
        CallSession current = session.getValue();
        if (current != null && current.status == Status.ENDED) {
            session.setValue(CallSession.idle());
        }
    }

    private void handleIncomingSignal(CallSignalDto signal) {
        if (signal == null || signal.type == null) {
            return;
        }
        CallSession current = session.getValue();

        if ("call.invite".equals(signal.type)) {
            if (current != null && current.status != Status.IDLE && current.status != Status.ENDED) {
                if (webSocketClient != null) {
                    webSocketClient.sendJson(CallSignalDto.reject(signal.callId, "busy"));
                }
                return;
            }
            CallSession incoming = new CallSession(
                    Status.INCOMING_RINGING,
                    signal.callId,
                    signal.conversationId,
                    signal.callerId,
                    signal.callerName,
                    signal.callerAvatarUrl,
                    System.currentTimeMillis(),
                    0L,
                    false,
                    false,
                    false,
                    null
            );
            session.setValue(incoming);
            scheduleRingTimeout(signal.callId);

            Intent intent = new Intent(appContext, CallActivity.class);
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            appContext.startActivity(intent);
            return;
        }

        if (current == null || current.callId == null || !current.callId.equals(signal.callId)) {
            return;
        }

        if ("call.accepted".equals(signal.type) && current.status == Status.OUTGOING_RINGING) {
            cancelRingTimeout();
            enterConnectedState(current);
        } else if ("call.rejected".equals(signal.type)) {
            cancelRingTimeout();
            endCallInternal(signal.reason == null ? "declined" : signal.reason, false);
        } else if ("call.ended".equals(signal.type)) {
            cancelRingTimeout();
            endCallInternal(signal.reason == null ? "ended" : signal.reason, false);
        }
    }

    private void enterConnectedState(CallSession current) {
        CallSession connected = new CallSession(
                Status.CONNECTED,
                current.callId,
                current.conversationId,
                current.peerUserId,
                current.peerName,
                current.peerAvatarUrl,
                current.ringStartedAtMs,
                System.currentTimeMillis(),
                false,
                false,
                current.outgoing,
                null
        );
        session.setValue(connected);
        String activeCallId = current.callId;
        voiceEngine.start(base64Pcm -> {
            if (webSocketClient != null) {
                webSocketClient.sendJson(CallSignalDto.audio(activeCallId, base64Pcm));
            }
        });
    }

    private void endCallInternal(String reason, boolean notifyPeer) {
        cancelRingTimeout();
        pendingInviteSignal = null;
        voiceEngine.stop();
        CallSession current = session.getValue();
        if (current == null || current.status == Status.IDLE || current.status == Status.ENDED) {
            return;
        }
        if (notifyPeer && webSocketClient != null && current.callId != null) {
            webSocketClient.sendJson(CallSignalDto.end(current.callId));
        }
        persistCallLogIfNeeded(current, reason);
        session.setValue(new CallSession(
                Status.ENDED,
                current.callId,
                current.conversationId,
                current.peerUserId,
                current.peerName,
                current.peerAvatarUrl,
                current.ringStartedAtMs,
                current.connectedAtMs,
                false,
                false,
                current.outgoing,
                reason
        ));
    }

    private void persistCallLogIfNeeded(CallSession endedSession, String reason) {
        if (endedSession.conversationId == null || endedSession.conversationId.trim().isEmpty()) {
            return;
        }
        boolean shouldRecord = endedSession.outgoing
                || "disconnected".equals(reason);
        if (!shouldRecord) {
            return;
        }
        String logPayload;
        if (endedSession.status == Status.CONNECTED && endedSession.connectedAtMs > 0L) {
            long durationSeconds = Math.max(
                    1L,
                    (System.currentTimeMillis() - endedSession.connectedAtMs) / 1000L
            );
            logPayload = CallLogFormatter.encodeCompleted(durationSeconds);
        } else {
            logPayload = CallLogFormatter.encodeMissed();
        }
        conversationRepository.sendMessage(
                endedSession.conversationId,
                UUID.randomUUID().toString(),
                logPayload,
                new ConversationRepository.MessageCallback() {
                    @Override
                    public void onSuccess(MessageDto message) {
                    }

                    @Override
                    public void onError(Throwable error) {
                    }
                }
        );
    }

    private void scheduleRingTimeout(String callId) {
        cancelRingTimeout();
        timeoutRunnable = () -> {
            CallSession current = session.getValue();
            if (current != null
                    && callId.equals(current.callId)
                    && (current.status == Status.OUTGOING_RINGING
                    || current.status == Status.INCOMING_RINGING)) {
                endCallInternal("timeout", true);
            }
        };
        mainHandler.postDelayed(timeoutRunnable, RING_TIMEOUT_MS);
    }

    private void cancelRingTimeout() {
        if (timeoutRunnable != null) {
            mainHandler.removeCallbacks(timeoutRunnable);
            timeoutRunnable = null;
        }
    }
}
