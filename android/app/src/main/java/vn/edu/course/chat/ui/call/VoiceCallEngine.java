package vn.edu.course.chat.ui.call;

import android.annotation.SuppressLint;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioManager;
import android.media.AudioRecord;
import android.media.AudioTrack;
import android.media.MediaRecorder;
import android.media.audiofx.AcousticEchoCanceler;
import android.media.audiofx.AutomaticGainControl;
import android.media.audiofx.NoiseSuppressor;
import android.util.Base64;

import java.util.concurrent.ArrayBlockingQueue;
import java.util.concurrent.BlockingQueue;

public final class VoiceCallEngine {
    private static final int SAMPLE_RATE = 16000;
    private static final int FRAME_BYTES = 1280; // 40ms @ 16kHz 16-bit mono

    public interface AudioFrameListener {
        void onAudioFrame(String base64Pcm);
    }

    private final Context appContext;
    private final AudioManager audioManager;
    private final BlockingQueue<byte[]> playbackQueue = new ArrayBlockingQueue<>(16);
    private volatile boolean running;
    private volatile boolean muted;
    private volatile boolean speakerOn;
    private AudioRecord audioRecord;
    private AudioTrack audioTrack;
    private AcousticEchoCanceler echoCanceler;
    private NoiseSuppressor noiseSuppressor;
    private AutomaticGainControl gainControl;
    private Thread captureThread;
    private Thread playbackThread;

    public VoiceCallEngine(Context context) {
        this.appContext = context.getApplicationContext();
        this.audioManager = (AudioManager) appContext.getSystemService(Context.AUDIO_SERVICE);
    }

    @SuppressLint("MissingPermission")
    public synchronized void start(AudioFrameListener frameListener) {
        if (running) {
            return;
        }
        running = true;
        muted = false;
        playbackQueue.clear();

        if (audioManager != null) {
            audioManager.setMode(AudioManager.MODE_IN_COMMUNICATION);
            audioManager.setSpeakerphoneOn(speakerOn);
        }

        int minRecBuffer = AudioRecord.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        int recBufferSize = Math.max(minRecBuffer, FRAME_BYTES * 4);
        audioRecord = new AudioRecord(
                MediaRecorder.AudioSource.VOICE_COMMUNICATION,
                SAMPLE_RATE,
                AudioFormat.CHANNEL_IN_MONO,
                AudioFormat.ENCODING_PCM_16BIT,
                recBufferSize
        );
        if (audioRecord.getState() == AudioRecord.STATE_INITIALIZED) {
            int sessionId = audioRecord.getAudioSessionId();
            if (AcousticEchoCanceler.isAvailable()) {
                echoCanceler = AcousticEchoCanceler.create(sessionId);
                if (echoCanceler != null) {
                    echoCanceler.setEnabled(true);
                }
            }
            if (NoiseSuppressor.isAvailable()) {
                noiseSuppressor = NoiseSuppressor.create(sessionId);
                if (noiseSuppressor != null) {
                    noiseSuppressor.setEnabled(true);
                }
            }
            if (AutomaticGainControl.isAvailable()) {
                gainControl = AutomaticGainControl.create(sessionId);
                if (gainControl != null) {
                    gainControl.setEnabled(true);
                }
            }
            audioRecord.startRecording();
        }

        int minPlayBuffer = AudioTrack.getMinBufferSize(
                SAMPLE_RATE,
                AudioFormat.CHANNEL_OUT_MONO,
                AudioFormat.ENCODING_PCM_16BIT
        );
        int playBufferSize = Math.max(minPlayBuffer, FRAME_BYTES * 4);
        audioTrack = new AudioTrack.Builder()
                .setAudioAttributes(new AudioAttributes.Builder()
                        .setUsage(AudioAttributes.USAGE_VOICE_COMMUNICATION)
                        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                        .build())
                .setAudioFormat(new AudioFormat.Builder()
                        .setSampleRate(SAMPLE_RATE)
                        .setEncoding(AudioFormat.ENCODING_PCM_16BIT)
                        .setChannelMask(AudioFormat.CHANNEL_OUT_MONO)
                        .build())
                .setTransferMode(AudioTrack.MODE_STREAM)
                .setBufferSizeInBytes(playBufferSize)
                .build();
        if (audioTrack.getState() == AudioTrack.STATE_INITIALIZED) {
            audioTrack.play();
        }

        captureThread = new Thread(() -> captureLoop(frameListener), "VoiceCapture");
        captureThread.start();
        playbackThread = new Thread(this::playbackLoop, "VoicePlayback");
        playbackThread.start();
    }

    public void enqueueIncomingBase64Audio(String base64Pcm) {
        if (!running || base64Pcm == null || base64Pcm.isEmpty()) {
            return;
        }
        try {
            byte[] decoded = Base64.decode(base64Pcm, Base64.NO_WRAP);
            if (!playbackQueue.offer(decoded)) {
                playbackQueue.poll();
                playbackQueue.offer(decoded);
            }
        } catch (IllegalArgumentException ignored) {
        }
    }

    public void setMuted(boolean muted) {
        this.muted = muted;
    }

    public void setSpeakerphoneOn(boolean speakerOn) {
        this.speakerOn = speakerOn;
        if (audioManager != null && running) {
            audioManager.setSpeakerphoneOn(speakerOn);
        }
    }

    public synchronized void stop() {
        if (!running) {
            return;
        }
        running = false;
        playbackQueue.clear();
        if (captureThread != null) {
            captureThread.interrupt();
            captureThread = null;
        }
        if (playbackThread != null) {
            playbackThread.interrupt();
            playbackThread = null;
        }
        releaseAudioEffects();
        if (audioRecord != null) {
            try {
                audioRecord.stop();
            } catch (IllegalStateException ignored) {
            }
            audioRecord.release();
            audioRecord = null;
        }
        if (audioTrack != null) {
            try {
                audioTrack.stop();
            } catch (IllegalStateException ignored) {
            }
            audioTrack.release();
            audioTrack = null;
        }
        if (audioManager != null) {
            audioManager.setSpeakerphoneOn(false);
            audioManager.setMode(AudioManager.MODE_NORMAL);
        }
    }

    private void captureLoop(AudioFrameListener listener) {
        byte[] buffer = new byte[FRAME_BYTES];
        while (running && !Thread.currentThread().isInterrupted()) {
            AudioRecord record = audioRecord;
            if (record == null || record.getState() != AudioRecord.STATE_INITIALIZED) {
                break;
            }
            int read = record.read(buffer, 0, buffer.length);
            if (read > 0 && !muted) {
                String encoded = Base64.encodeToString(buffer, 0, read, Base64.NO_WRAP);
                listener.onAudioFrame(encoded);
            }
        }
    }

    private void playbackLoop() {
        while (running && !Thread.currentThread().isInterrupted()) {
            try {
                byte[] frame = playbackQueue.take();
                AudioTrack track = audioTrack;
                if (track != null && track.getState() == AudioTrack.STATE_INITIALIZED) {
                    track.write(frame, 0, frame.length);
                }
            } catch (InterruptedException ignored) {
                break;
            }
        }
    }

    private void releaseAudioEffects() {
        if (echoCanceler != null) {
            echoCanceler.release();
            echoCanceler = null;
        }
        if (noiseSuppressor != null) {
            noiseSuppressor.release();
            noiseSuppressor = null;
        }
        if (gainControl != null) {
            gainControl.release();
            gainControl = null;
        }
    }
}
