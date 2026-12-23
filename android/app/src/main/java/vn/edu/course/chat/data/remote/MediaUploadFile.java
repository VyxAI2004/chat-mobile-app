package vn.edu.course.chat.data.remote;

import android.content.ContentResolver;
import android.database.Cursor;
import android.net.Uri;
import android.provider.OpenableColumns;
import android.webkit.MimeTypeMap;

import java.io.File;
import java.io.IOException;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Locale;
import java.util.Set;

import okhttp3.MediaType;
import okhttp3.MultipartBody;
import okhttp3.RequestBody;

public final class MediaUploadFile {
    private static final Set<String> SUPPORTED_MIME_TYPES = Collections.unmodifiableSet(
            new HashSet<>(Arrays.asList(
                    "image/jpeg",
                    "image/png",
                    "image/webp",
                    "image/gif",
                    "audio/mpeg",
                    "audio/mp4",
                    "audio/ogg",
                    "audio/wav",
                    "audio/x-wav",
                    "audio/aac",
                    "video/mp4",
                    "application/msword",
                    "application/pdf",
                    "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                    "application/zip",
                    "text/plain"
            ))
    );

    public final String fileName;
    public final String mimeType;
    public final MultipartBody.Part part;

    private MediaUploadFile(String fileName, String mimeType, MultipartBody.Part part) {
        this.fileName = fileName;
        this.mimeType = mimeType;
        this.part = part;
    }

    public static MediaUploadFile from(
            ContentResolver contentResolver,
            Uri uri
    ) throws IOException {
        String fileName = getDisplayName(contentResolver, uri);
        String mimeType = contentResolver.getType(uri);
        if (mimeType == null) {
            String extension = MimeTypeMap.getFileExtensionFromUrl(fileName);
            mimeType = MimeTypeMap.getSingleton()
                    .getMimeTypeFromExtension(extension.toLowerCase(Locale.ROOT));
        }
        if (mimeType == null || !SUPPORTED_MIME_TYPES.contains(mimeType)) {
            throw new IllegalArgumentException("Unsupported media type.");
        }

        fileName = sanitizeFileName(fileName);
        if (!hasExtension(fileName)) {
            fileName += "." + extensionForMimeType(mimeType);
        }
        long contentLength = getContentLength(contentResolver, uri);
        ContentUriRequestBody requestBody = new ContentUriRequestBody(
                contentResolver,
                uri,
                mimeType,
                contentLength
        );
        MultipartBody.Part part = MultipartBody.Part.createFormData(
                "file",
                fileName,
                requestBody
        );
        return new MediaUploadFile(fileName, mimeType, part);
    }

    public static MediaUploadFile fromFile(File file, String mimeType) throws IOException {
        if (file == null || !file.isFile() || file.length() <= 0) {
            throw new IOException("Recorded media file is missing or empty.");
        }
        if (mimeType == null || !SUPPORTED_MIME_TYPES.contains(mimeType)) {
            throw new IllegalArgumentException("Unsupported media type.");
        }
        String fileName = sanitizeFileName(file.getName());
        if (!hasExtension(fileName)) {
            fileName += "." + extensionForMimeType(mimeType);
        }
        RequestBody requestBody = RequestBody.create(file, MediaType.parse(mimeType));
        MultipartBody.Part part = MultipartBody.Part.createFormData(
                "file",
                fileName,
                requestBody
        );
        return new MediaUploadFile(fileName, mimeType, part);
    }

    private static String getDisplayName(ContentResolver resolver, Uri uri)
            throws IOException {
        try (Cursor cursor = resolver.query(
                uri,
                new String[]{OpenableColumns.DISPLAY_NAME},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int nameColumn = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME);
                if (nameColumn >= 0) {
                    String name = cursor.getString(nameColumn);
                    if (name != null && !name.trim().isEmpty()) {
                        return name;
                    }
                }
            }
        }
        String lastPathSegment = uri.getLastPathSegment();
        return lastPathSegment == null || lastPathSegment.trim().isEmpty()
                ? "attachment"
                : lastPathSegment;
    }

    private static long getContentLength(ContentResolver resolver, Uri uri) {
        try (Cursor cursor = resolver.query(
                uri,
                new String[]{OpenableColumns.SIZE},
                null,
                null,
                null
        )) {
            if (cursor != null && cursor.moveToFirst()) {
                int sizeColumn = cursor.getColumnIndex(OpenableColumns.SIZE);
                if (sizeColumn >= 0 && !cursor.isNull(sizeColumn)) {
                    return cursor.getLong(sizeColumn);
                }
            }
        }
        return -1;
    }

    private static String sanitizeFileName(String fileName) {
        String sanitized = fileName
                .replace('/', '_')
                .replace('\\', '_')
                .replace('\r', '_')
                .replace('\n', '_')
                .trim();
        return sanitized.isEmpty() ? "attachment" : sanitized;
    }

    private static boolean hasExtension(String fileName) {
        String name = new File(fileName).getName();
        int dot = name.lastIndexOf('.');
        return dot > 0 && dot < name.length() - 1;
    }

    private static String extensionForMimeType(String mimeType) {
        switch (mimeType) {
            case "image/jpeg":
                return "jpg";
            case "image/png":
                return "png";
            case "image/webp":
                return "webp";
            case "image/gif":
                return "gif";
            case "audio/mpeg":
                return "mp3";
            case "audio/mp4":
                return "m4a";
            case "audio/ogg":
                return "ogg";
            case "audio/wav":
            case "audio/x-wav":
                return "wav";
            case "audio/aac":
                return "aac";
            case "video/mp4":
                return "mp4";
            case "application/msword":
                return "doc";
            case "application/pdf":
                return "pdf";
            case "application/vnd.openxmlformats-officedocument.wordprocessingml.document":
                return "docx";
            case "application/zip":
                return "zip";
            case "text/plain":
                return "txt";
            default:
                throw new IllegalArgumentException("Unsupported media type.");
        }
    }
}
