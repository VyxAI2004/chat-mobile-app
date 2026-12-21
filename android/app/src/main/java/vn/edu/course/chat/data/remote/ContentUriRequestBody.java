package vn.edu.course.chat.data.remote;

import android.content.ContentResolver;
import android.net.Uri;

import java.io.IOException;
import java.io.InputStream;
import java.util.Objects;

import okhttp3.MediaType;
import okhttp3.RequestBody;
import okio.BufferedSink;

public final class ContentUriRequestBody extends RequestBody {
    private final ContentResolver contentResolver;
    private final Uri uri;
    private final MediaType mediaType;
    private final long contentLength;

    public ContentUriRequestBody(
            ContentResolver contentResolver,
            Uri uri,
            String mimeType,
            long contentLength
    ) {
        this.contentResolver = Objects.requireNonNull(contentResolver, "contentResolver");
        this.uri = Objects.requireNonNull(uri, "uri");
        this.mediaType = MediaType.parse(Objects.requireNonNull(mimeType, "mimeType"));
        this.contentLength = contentLength;
    }

    @Override
    public MediaType contentType() {
        return mediaType;
    }

    @Override
    public long contentLength() {
        return contentLength;
    }

    @Override
    public void writeTo(BufferedSink sink) throws IOException {
        try (InputStream input = contentResolver.openInputStream(uri)) {
            if (input == null) {
                throw new IOException("Unable to open the selected media.");
            }
            byte[] buffer = new byte[8192];
            int bytesRead;
            while ((bytesRead = input.read(buffer)) != -1) {
                sink.write(buffer, 0, bytesRead);
            }
        }
    }
}
