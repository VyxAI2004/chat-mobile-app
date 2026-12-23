package vn.edu.course.chat.ui.chat;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.media.MediaPlayer;
import android.net.Uri;
import android.widget.ImageView;

import androidx.core.content.FileProvider;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.regex.Pattern;

import okhttp3.ResponseBody;
import retrofit2.Response;
import vn.edu.course.chat.data.remote.ApiService;

public final class MediaContentLoader {
    private static final Pattern MEDIA_URL_PATTERN = Pattern.compile(
            "^media/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.[a-z0-9]{1,10}$"
    );
    private static final int MAX_IMAGE_WIDTH = 900;
    private static final int MAX_IMAGE_HEIGHT = 1200;

    private final Context applicationContext;
    private final ApiService apiService;
    private final ExecutorService executor = Executors.newSingleThreadExecutor();
    private final android.util.LruCache<String, Bitmap> bitmapCache;
    private final Object audioLock = new Object();
    private MediaPlayer activeAudioPlayer;
    private String activeAudioUrl;

    public MediaContentLoader(Context context, ApiService apiService) {
        applicationContext = context.getApplicationContext();
        this.apiService = apiService;
        int cacheSize = Math.max(
                1024 * 1024,
                (int) (Runtime.getRuntime().maxMemory() / 16)
        );
        bitmapCache = new android.util.LruCache<String, Bitmap>(cacheSize) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    public void loadImage(String mediaUrl, ImageView imageView) {
        imageView.setTag(mediaUrl);
        imageView.setImageResource(android.R.drawable.ic_menu_gallery);
        Bitmap cachedBitmap = bitmapCache.get(mediaUrl);
        if (cachedBitmap != null) {
            imageView.setImageBitmap(cachedBitmap);
            return;
        }

        executor.execute(() -> {
            try {
                File file = getCachedMedia(mediaUrl);
                Bitmap bitmap = decodeSampledBitmap(file);
                if (bitmap == null) {
                    throw new IOException("The downloaded image could not be decoded.");
                }
                bitmapCache.put(mediaUrl, bitmap);
                imageView.post(() -> {
                    if (mediaUrl.equals(imageView.getTag())) {
                        imageView.setImageBitmap(bitmap);
                    }
                });
            } catch (IOException | IllegalArgumentException error) {
                imageView.post(() -> {
                    if (mediaUrl.equals(imageView.getTag())) {
                        imageView.setImageResource(android.R.drawable.ic_menu_report_image);
                    }
                });
            }
        });
    }

    public void openFile(
            Activity activity,
            String mediaUrl,
            String mimeType,
            OpenFileErrorListener errorListener
    ) {
        executor.execute(() -> {
            try {
                File file = getCachedMedia(mediaUrl);
                Uri contentUri = FileProvider.getUriForFile(
                        applicationContext,
                        applicationContext.getPackageName() + ".fileprovider",
                        file
                );
                Intent intent = new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(contentUri, mimeType == null ? "*/*" : mimeType)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                activity.runOnUiThread(() -> {
                    if (activity.isFinishing() || activity.isDestroyed()) {
                        return;
                    }
                    try {
                        activity.startActivity(intent);
                    } catch (ActivityNotFoundException error) {
                        errorListener.onError(error);
                    }
                });
            } catch (IOException | IllegalArgumentException | SecurityException error) {
                activity.runOnUiThread(() -> errorListener.onError(error));
            }
        });
    }

    public void toggleAudioPlayback(
            Activity activity,
            String mediaUrl,
            OpenFileErrorListener errorListener
    ) {
        synchronized (audioLock) {
            if (activeAudioPlayer != null && mediaUrl.equals(activeAudioUrl)) {
                stopActiveAudioLocked();
                return;
            }
            stopActiveAudioLocked();
        }

        executor.execute(() -> {
            try {
                File file = getCachedMedia(mediaUrl);
                MediaPlayer player = new MediaPlayer();
                player.setDataSource(file.getAbsolutePath());
                player.prepare();
                player.setOnCompletionListener(mp -> {
                    synchronized (audioLock) {
                        if (activeAudioPlayer == mp) {
                            stopActiveAudioLocked();
                        }
                    }
                });
                synchronized (audioLock) {
                    stopActiveAudioLocked();
                    activeAudioPlayer = player;
                    activeAudioUrl = mediaUrl;
                    player.start();
                }
            } catch (IOException | IllegalArgumentException | IllegalStateException error) {
                activity.runOnUiThread(() -> errorListener.onError(error));
            }
        });
    }

    private void stopActiveAudioLocked() {
        if (activeAudioPlayer != null) {
            try {
                if (activeAudioPlayer.isPlaying()) {
                    activeAudioPlayer.stop();
                }
            } catch (IllegalStateException ignored) {
            }
            activeAudioPlayer.release();
            activeAudioPlayer = null;
            activeAudioUrl = null;
        }
    }

    public void close() {
        synchronized (audioLock) {
            stopActiveAudioLocked();
        }
        executor.shutdownNow();
        bitmapCache.evictAll();
    }

    private File getCachedMedia(String mediaUrl) throws IOException {
        if (mediaUrl == null || !MEDIA_URL_PATTERN.matcher(mediaUrl).matches()) {
            throw new IOException("The media URL is invalid.");
        }
        File mediaDirectory = new File(applicationContext.getCacheDir(), "chat_media");
        if (!mediaDirectory.isDirectory() && !mediaDirectory.mkdirs()) {
            throw new IOException("Unable to create the media cache directory.");
        }
        String fileName = mediaUrl.substring("media/".length());
        File targetFile = new File(mediaDirectory, fileName);
        if (targetFile.isFile() && targetFile.length() > 0) {
            return targetFile;
        }
        if (targetFile.exists() && !targetFile.delete()) {
            throw new IOException("Unable to replace the incomplete media cache file.");
        }

        File temporaryFile = File.createTempFile("media-", ".tmp", mediaDirectory);
        try {
            downloadMedia(mediaUrl, temporaryFile);
            if (!temporaryFile.renameTo(targetFile)) {
                if (targetFile.isFile() && targetFile.length() > 0) {
                    return targetFile;
                }
                throw new IOException("Unable to save the downloaded media.");
            }
            return targetFile;
        } finally {
            if (temporaryFile.exists()) {
                temporaryFile.delete();
            }
        }
    }

    private void downloadMedia(String mediaUrl, File destination) throws IOException {
        String path = mediaUrl.startsWith("api/")
                ? mediaUrl.substring("api/".length())
                : mediaUrl;
        Response<ResponseBody> response;
        try {
            response = apiService.getMedia(path).execute();
        } catch (IOException error) {
            throw error;
        }
        if (!response.isSuccessful()) {
            ResponseBody errorBody = response.errorBody();
            if (errorBody != null) {
                errorBody.close();
            }
            throw new IOException("Media download failed with HTTP " + response.code());
        }

        ResponseBody body = response.body();
        if (body == null) {
            throw new IOException("Media response body is missing.");
        }
        try (InputStream input = body.byteStream();
             FileOutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                output.write(buffer, 0, bytesRead);
            }
            if (destination.length() == 0) {
                throw new IOException("The downloaded media is empty.");
            }
        } finally {
            body.close();
        }
    }

    private Bitmap decodeSampledBitmap(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        options.inSampleSize = calculateInSampleSize(
                options.outWidth,
                options.outHeight
        );
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
    }

    private int calculateInSampleSize(int width, int height) {
        int sampleSize = 1;
        while (width / sampleSize > MAX_IMAGE_WIDTH
                || height / sampleSize > MAX_IMAGE_HEIGHT) {
            sampleSize *= 2;
        }
        return sampleSize;
    }

    public interface OpenFileErrorListener {
        void onError(Throwable error);
    }
}
