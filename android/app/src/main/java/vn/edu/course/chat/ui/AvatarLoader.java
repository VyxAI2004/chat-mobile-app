package vn.edu.course.chat.ui;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Shader;
import android.util.LruCache;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.regex.Pattern;

import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.ResponseBody;
import retrofit2.Response;
import vn.edu.course.chat.data.remote.ApiService;

public final class AvatarLoader {
    private static final int MAX_AVATAR_PX = 256;
    private static final Pattern INTERNAL_MEDIA_PATTERN = Pattern.compile(
            "^(api/)?media/[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}\\.[a-z0-9]{1,10}$"
    );

    private final Context applicationContext;
    private final ApiService apiService;
    private final OkHttpClient externalClient;
    private final ExecutorService executor = Executors.newFixedThreadPool(3);
    private final LruCache<String, Bitmap> memoryCache;

    public AvatarLoader(Context context, ApiService apiService) {
        this.applicationContext = context.getApplicationContext();
        this.apiService = apiService;
        this.externalClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(15, TimeUnit.SECONDS)
                .build();
        int cacheSize = Math.max(
                1024 * 1024,
                (int) (Runtime.getRuntime().maxMemory() / 16)
        );
        this.memoryCache = new LruCache<String, Bitmap>(cacheSize) {
            @Override
            protected int sizeOf(String key, Bitmap value) {
                return value.getByteCount();
            }
        };
    }

    public static boolean isValidAvatarUrl(String rawUrl) {
        if (rawUrl == null || rawUrl.trim().isEmpty()) {
            return true;
        }
        String trimmed = rawUrl.trim();
        if (trimmed.length() > 500) {
            return false;
        }
        return isExternalHttpUrl(trimmed) || isInternalMediaUrl(trimmed);
    }

    public static boolean isExternalHttpUrl(String url) {
        if (url == null) {
            return false;
        }
        String lower = url.trim().toLowerCase();
        return lower.startsWith("https://") || lower.startsWith("http://");
    }

    public static boolean isInternalMediaUrl(String url) {
        return url != null && INTERNAL_MEDIA_PATTERN.matcher(url.trim()).matches();
    }

    public void loadAvatar(
            String rawAvatarUrl,
            ImageView imageView,
            TextView initialsView
    ) {
        String avatarUrl = rawAvatarUrl == null ? "" : rawAvatarUrl.trim();
        imageView.setTag(avatarUrl);
        if (avatarUrl.isEmpty() || !isValidAvatarUrl(avatarUrl)) {
            imageView.setImageDrawable(null);
            imageView.setVisibility(View.GONE);
            initialsView.setVisibility(View.VISIBLE);
            return;
        }

        Bitmap cached = memoryCache.get(avatarUrl);
        if (cached != null) {
            imageView.setImageBitmap(cached);
            imageView.setVisibility(View.VISIBLE);
            initialsView.setVisibility(View.GONE);
            return;
        }

        imageView.setVisibility(View.GONE);
        initialsView.setVisibility(View.VISIBLE);

        executor.execute(() -> {
            try {
                File file = getCachedAvatarFile(avatarUrl);
                Bitmap decoded = decodeSampledBitmap(file);
                if (decoded == null) {
                    file.delete();
                    return;
                }
                Bitmap circular = toCircularBitmap(decoded);
                if (circular != decoded) {
                    decoded.recycle();
                }
                memoryCache.put(avatarUrl, circular);
                imageView.post(() -> {
                    if (avatarUrl.equals(imageView.getTag())) {
                        imageView.setImageBitmap(circular);
                        imageView.setVisibility(View.VISIBLE);
                        initialsView.setVisibility(View.GONE);
                    }
                });
            } catch (IOException | RuntimeException ignored) {
            }
        });
    }

    private File getCachedAvatarFile(String avatarUrl) throws IOException {
        File cacheDir = new File(applicationContext.getCacheDir(), "chat_avatars");
        if (!cacheDir.isDirectory() && !cacheDir.mkdirs()) {
            throw new IOException("Unable to create avatar cache directory.");
        }
        File target = new File(cacheDir, sha256Hex(avatarUrl) + ".img");
        if (target.isFile() && target.length() > 0) {
            return target;
        }

        File temp = File.createTempFile("avatar-", ".tmp", cacheDir);
        try {
            if (isInternalMediaUrl(avatarUrl)) {
                downloadInternalMedia(avatarUrl, temp);
            } else {
                downloadExternalUrl(avatarUrl, temp);
            }
            if (!temp.renameTo(target) && !(target.isFile() && target.length() > 0)) {
                throw new IOException("Unable to persist cached avatar.");
            }
            return target;
        } finally {
            if (temp.exists()) {
                temp.delete();
            }
        }
    }

    private void downloadInternalMedia(String avatarUrl, File destination) throws IOException {
        String path = avatarUrl.startsWith("api/")
                ? avatarUrl.substring("api/".length())
                : avatarUrl;
        Response<ResponseBody> response = apiService.getMedia(path).execute();
        if (!response.isSuccessful() || response.body() == null) {
            if (response.errorBody() != null) {
                response.errorBody().close();
            }
            throw new IOException("Avatar download failed with HTTP " + response.code());
        }
        writeBodyToFile(response.body(), destination);
    }

    private void downloadExternalUrl(String avatarUrl, File destination) throws IOException {
        Request request = new Request.Builder().url(avatarUrl).build();
        try (okhttp3.Response response = externalClient.newCall(request).execute()) {
            if (!response.isSuccessful() || response.body() == null) {
                throw new IOException("External avatar download failed: HTTP " + response.code());
            }
            writeBodyToFile(response.body(), destination);
        }
    }

    private void writeBodyToFile(ResponseBody body, File destination) throws IOException {
        try (InputStream input = body.byteStream();
             FileOutputStream output = new FileOutputStream(destination)) {
            byte[] buffer = new byte[8192];
            int read;
            long total = 0;
            while ((read = input.read(buffer)) != -1) {
                total += read;
                if (total > 10 * 1024 * 1024) {
                    throw new IOException("Avatar image exceeds 10MB limit.");
                }
                output.write(buffer, 0, read);
            }
            if (total == 0) {
                throw new IOException("Avatar image is empty.");
            }
        } finally {
            body.close();
        }
    }

    private static Bitmap decodeSampledBitmap(File file) {
        BitmapFactory.Options options = new BitmapFactory.Options();
        options.inJustDecodeBounds = true;
        BitmapFactory.decodeFile(file.getAbsolutePath(), options);
        if (options.outWidth <= 0 || options.outHeight <= 0) {
            return null;
        }
        int sampleSize = 1;
        while (options.outWidth / sampleSize > MAX_AVATAR_PX * 2
                || options.outHeight / sampleSize > MAX_AVATAR_PX * 2) {
            sampleSize *= 2;
        }
        options.inSampleSize = sampleSize;
        options.inJustDecodeBounds = false;
        return BitmapFactory.decodeFile(file.getAbsolutePath(), options);
    }

    private static Bitmap toCircularBitmap(Bitmap source) {
        int size = Math.min(source.getWidth(), source.getHeight());
        int x = (source.getWidth() - size) / 2;
        int y = (source.getHeight() - size) / 2;
        Bitmap squared = Bitmap.createBitmap(source, x, y, size, size);
        Bitmap output = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(output);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setShader(new BitmapShader(squared, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP));
        float radius = size / 2f;
        canvas.drawCircle(radius, radius, radius, paint);
        if (squared != source) {
            squared.recycle();
        }
        return output;
    }

    private static String sha256Hex(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException error) {
            return String.valueOf(value.hashCode());
        }
    }
}
