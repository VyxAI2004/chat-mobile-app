package vn.edu.course.chat.ui.chat;

import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.MessageDto;
import vn.edu.course.chat.ui.call.CallLogFormatter;

public final class MessageAdapter extends RecyclerView.Adapter<RecyclerView.ViewHolder> {
    private static final int VIEW_TYPE_MESSAGE = 0;
    private static final int VIEW_TYPE_DATE = 1;
    private static final int VIEW_TYPE_CALL_LOG = 2;

    public interface OnMessageLongClickListener {
        void onMessageLongClick(MessageDto message);
    }

    private final List<MessageDto> messages = new ArrayList<>();
    private final List<Object> displayItems = new ArrayList<>();
    private final Set<String> expandedTimestampIds = new HashSet<>();
    private final Set<String> lastTimestampKeys = new HashSet<>();
    private final Activity activity;
    private final MediaContentLoader mediaContentLoader;
    private final boolean groupConversation;
    private OnMessageLongClickListener longClickListener;
    private String currentUserId;
    private String latestOwnMessageId;
    private boolean peerRepliedAfterLatestOwnMessage;
    private ChatTheme chatTheme = ChatTheme.DEFAULT;

    public MessageAdapter(
            Activity activity,
            MediaContentLoader mediaContentLoader,
            boolean groupConversation
    ) {
        this.activity = activity;
        this.mediaContentLoader = mediaContentLoader;
        this.groupConversation = groupConversation;
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        if (viewType == VIEW_TYPE_DATE) {
            View itemView = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_date_header, parent, false);
            return new DateHeaderViewHolder(itemView);
        }
        if (viewType == VIEW_TYPE_CALL_LOG) {
            View itemView = LayoutInflater.from(parent.getContext())
                    .inflate(R.layout.item_call_log, parent, false);
            return new CallLogViewHolder(itemView);
        }
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message, parent, false);
        return new MessageViewHolder(
                itemView,
                activity,
                mediaContentLoader,
                groupConversation,
                this
        );
    }

    public void setChatTheme(ChatTheme theme) {
        chatTheme = theme == null ? ChatTheme.DEFAULT : theme;
        notifyDataSetChanged();
    }

    public void setOnMessageLongClickListener(OnMessageLongClickListener listener) {
        this.longClickListener = listener;
    }

    boolean handleMessageLongClick(MessageDto message) {
        if (longClickListener != null && message != null && !message.recalled
                && currentUserId != null && currentUserId.equals(message.senderId)) {
            longClickListener.onMessageLongClick(message);
            return true;
        }
        return false;
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder holder, int position) {
        Object item = displayItems.get(position);
        if (item instanceof String) {
            ((DateHeaderViewHolder) holder).bind((String) item, chatTheme);
            return;
        }
        MessageDto message = (MessageDto) item;
        if (holder instanceof CallLogViewHolder) {
            ((CallLogViewHolder) holder).bind(message, currentUserId);
            return;
        }
        boolean showTimestampByDefault = lastTimestampKeys.contains(
                timestampKey(message)
        );
        ((MessageViewHolder) holder).bind(
                message,
                currentUserId,
                !groupConversation
                        && !peerRepliedAfterLatestOwnMessage
                        && message.id != null
                        && message.id.equals(latestOwnMessageId),
                showTimestampByDefault,
                chatTheme
        );
    }

    @Override
    public int getItemViewType(int position) {
        Object item = displayItems.get(position);
        if (item instanceof String) {
            return VIEW_TYPE_DATE;
        }
        MessageDto message = (MessageDto) item;
        if ("TEXT".equals(message.type) && CallLogFormatter.isCallLog(message.text)) {
            return VIEW_TYPE_CALL_LOG;
        }
        return VIEW_TYPE_MESSAGE;
    }

    @Override
    public int getItemCount() {
        return displayItems.size();
    }

    public int findPositionForMessageId(String messageId) {
        if (messageId == null) {
            return RecyclerView.NO_POSITION;
        }
        for (int index = 0; index < displayItems.size(); index++) {
            Object item = displayItems.get(index);
            if (item instanceof MessageDto && messageId.equals(((MessageDto) item).id)) {
                return index;
            }
        }
        return RecyclerView.NO_POSITION;
    }

    public void setMessages(List<MessageDto> items, String userId) {
        messages.clear();
        messages.addAll(items);
        currentUserId = userId;
        latestOwnMessageId = null;
        peerRepliedAfterLatestOwnMessage = false;
        if (currentUserId != null) {
            int latestOwnMessageIndex = -1;
            for (int index = messages.size() - 1; index >= 0; index--) {
                MessageDto message = messages.get(index);
                if (currentUserId.equals(message.senderId)) {
                    latestOwnMessageId = message.id;
                    latestOwnMessageIndex = index;
                    break;
                }
            }
            peerRepliedAfterLatestOwnMessage = latestOwnMessageIndex >= 0
                    && latestOwnMessageIndex < messages.size() - 1;
        }
        displayItems.clear();
        String lastLabel = null;
        for (MessageDto message : messages) {
            String label = formatDateLabel(message.serverTimeMs);
            if (!label.isEmpty() && !label.equals(lastLabel)) {
                displayItems.add(label);
                lastLabel = label;
            }
            displayItems.add(message);
        }
        lastTimestampKeys.clear();
        Map<String, String> lastKeyBySender = new HashMap<>();
        for (MessageDto message : messages) {
            lastKeyBySender.put(message.senderId, timestampKey(message));
        }
        lastTimestampKeys.addAll(lastKeyBySender.values());
        notifyDataSetChanged();
    }

    private String formatDateLabel(long serverTimeMs) {
        if (serverTimeMs <= 0) {
            return "";
        }
        Date date = new Date(serverTimeMs);
        Calendar sent = Calendar.getInstance();
        sent.setTime(date);
        Calendar now = Calendar.getInstance();
        if (now.get(Calendar.YEAR) == sent.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == sent.get(Calendar.DAY_OF_YEAR)) {
            return activity.getString(R.string.date_today);
        }
        now.add(Calendar.DAY_OF_YEAR, -1);
        if (now.get(Calendar.YEAR) == sent.get(Calendar.YEAR)
                && now.get(Calendar.DAY_OF_YEAR) == sent.get(Calendar.DAY_OF_YEAR)) {
            return activity.getString(R.string.conversation_time_yesterday);
        }
        return new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()).format(date);
    }

    private String timestampKey(MessageDto message) {
        if (message.id != null) {
            return "id:" + message.id;
        }
        if (message.clientId != null) {
            return "client:" + message.clientId;
        }
        return "time:" + message.serverTimeMs + "-" + message.senderId;
    }

    boolean isTimestampExpanded(MessageDto message) {
        return expandedTimestampIds.contains(timestampKey(message));
    }

    void toggleTimestamp(MessageDto message) {
        String key = timestampKey(message);
        if (!expandedTimestampIds.remove(key)) {
            expandedTimestampIds.add(key);
        }
        int position = displayItems.indexOf(message);
        if (position >= 0) {
            notifyItemChanged(position);
        }
    }

    static final class DateHeaderViewHolder extends RecyclerView.ViewHolder {
        private final TextView dateSeparator;

        DateHeaderViewHolder(@NonNull View itemView) {
            super(itemView);
            dateSeparator = itemView.findViewById(R.id.date_separator);
        }

        void bind(String label, ChatTheme theme) {
            dateSeparator.setText(label);
            int color = theme.isCustom()
                    ? theme.secondaryTextColor
                    : ContextCompat.getColor(itemView.getContext(), R.color.on_surface_variant);
            dateSeparator.setTextColor(color);
        }
    }

    static final class CallLogViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout row;
        private final ImageView icon;
        private final TextView title;
        private final TextView subtitle;

        CallLogViewHolder(@NonNull View itemView) {
            super(itemView);
            row = itemView.findViewById(R.id.call_log_row);
            icon = itemView.findViewById(R.id.call_log_icon);
            title = itemView.findViewById(R.id.call_log_title);
            subtitle = itemView.findViewById(R.id.call_log_subtitle);
        }

        void bind(MessageDto message, String currentUserId) {
            boolean isOwnMessage = currentUserId != null
                    && currentUserId.equals(message.senderId);
            row.setGravity(isOwnMessage ? Gravity.END : Gravity.START);

            boolean missed = CallLogFormatter.isMissedCall(message.text);
            GradientDrawable badge = new GradientDrawable();
            badge.setShape(GradientDrawable.OVAL);
            if (missed) {
                badge.setColor(0xFFFEE2E2);
                icon.setBackground(badge);
                icon.setColorFilter(0xFFDC2626);
                title.setText(R.string.call_log_missed_title);
                title.setTextColor(0xFFDC2626);
            } else {
                badge.setColor(0xFFDCFCE7);
                icon.setBackground(badge);
                icon.setColorFilter(0xFF16A34A);
                title.setText(R.string.call_log_voice_title);
                title.setTextColor(ContextCompat.getColor(
                        itemView.getContext(),
                        R.color.on_surface
                ));
            }

            String timePart = message.serverTimeMs > 0
                    ? new SimpleDateFormat("HH:mm", Locale.getDefault())
                    .format(new Date(message.serverTimeMs))
                    : "";
            if (missed) {
                String label = itemView.getContext().getString(R.string.call_log_missed_subtitle);
                subtitle.setText(timePart.isEmpty() ? label : label + " · " + timePart);
            } else {
                long durationSec = CallLogFormatter.parseCompletedDurationSeconds(message.text);
                String durationText = CallLogFormatter.formatDuration(durationSec);
                subtitle.setText(timePart.isEmpty() ? durationText : durationText + " · " + timePart);
            }
        }
    }

    static final class MessageViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout row;
        private final TextView messageText;
        private final TextView receiptStatus;
        private final TextView messageTime;
        private final ImageView messageImage;
        private final Activity activity;
        private final MediaContentLoader mediaContentLoader;
        private final boolean groupConversation;
        private final MessageAdapter adapter;

        MessageViewHolder(
                @NonNull View itemView,
                Activity activity,
                MediaContentLoader mediaContentLoader,
                boolean groupConversation,
                MessageAdapter adapter
        ) {
            super(itemView);
            row = itemView.findViewById(R.id.message_row);
            messageText = itemView.findViewById(R.id.message_text);
            messageImage = itemView.findViewById(R.id.message_image);
            receiptStatus = itemView.findViewById(R.id.message_receipt_status);
            messageTime = itemView.findViewById(R.id.message_time);
            this.activity = activity;
            this.mediaContentLoader = mediaContentLoader;
            this.groupConversation = groupConversation;
            this.adapter = adapter;
        }

        void bind(
                MessageDto message,
                String currentUserId,
                boolean isLatestOwnMessage,
                boolean showTimestampByDefault,
                ChatTheme theme
        ) {
            boolean isOwnMessage = currentUserId != null
                    && currentUserId.equals(message.senderId);
            row.setGravity(isOwnMessage ? Gravity.END : Gravity.START);

            int secondaryColor = theme.isCustom()
                    ? theme.secondaryTextColor
                    : ContextCompat.getColor(itemView.getContext(), R.color.on_surface_variant);

            boolean showReceipt = !groupConversation
                    && isOwnMessage
                    && isLatestOwnMessage;
            receiptStatus.setVisibility(showReceipt ? View.VISIBLE : View.GONE);
            if (showReceipt) {
                receiptStatus.setText(message.readByPeer
                        ? R.string.message_read
                        : R.string.message_sent);
                receiptStatus.setTextColor(secondaryColor);
            }
            int bubbleBackground = isOwnMessage
                    ? theme.outgoingBubbleResId
                    : theme.incomingBubbleResId;
            boolean showTimestamp = message.serverTimeMs > 0
                    && (showTimestampByDefault || adapter.isTimestampExpanded(message));
            if (showTimestamp) {
                messageTime.setText(new SimpleDateFormat(
                        "HH:mm", Locale.getDefault()
                ).format(new Date(message.serverTimeMs)));
                messageTime.setGravity(isOwnMessage ? Gravity.END : Gravity.START);
                messageTime.setTextColor(secondaryColor);
                messageTime.setVisibility(View.VISIBLE);
            } else {
                messageTime.setVisibility(View.GONE);
            }
            itemView.setOnClickListener(view -> adapter.toggleTimestamp(message));
            View.OnLongClickListener bubbleLongClick = view -> adapter.handleMessageLongClick(message);
            itemView.setOnLongClickListener(bubbleLongClick);
            messageText.setOnClickListener(null);
            messageText.setOnLongClickListener(bubbleLongClick);
            messageImage.setOnClickListener(null);
            if (message.recalled) {
                messageImage.setVisibility(View.GONE);
                messageText.setVisibility(View.VISIBLE);
                messageText.setBackgroundResource(bubbleBackground);
                messageText.setTypeface(null, Typeface.ITALIC);
                messageText.setTextColor(secondaryColor);
                messageText.setText(isOwnMessage
                        ? R.string.message_recalled_by_you
                        : R.string.message_recalled_by_other);
                messageText.setOnClickListener(view -> adapter.toggleTimestamp(message));
                messageText.setOnLongClickListener(null);
                itemView.setOnLongClickListener(null);
                return;
            }
            messageText.setTypeface(null, Typeface.NORMAL);
            if ("IMAGE".equals(message.type) && message.mediaUrl != null) {
                messageText.setVisibility(View.GONE);
                messageImage.setVisibility(View.VISIBLE);
                messageImage.setBackgroundResource(bubbleBackground);
                mediaContentLoader.loadImage(message.mediaUrl, messageImage);
                messageImage.setOnClickListener(view -> openMedia(message));
                messageImage.setOnLongClickListener(view -> {
                    if (adapter.handleMessageLongClick(message)) {
                        return true;
                    }
                    adapter.toggleTimestamp(message);
                    return true;
                });
            } else {
                messageImage.setVisibility(View.GONE);
                messageText.setVisibility(View.VISIBLE);
                messageText.setBackgroundResource(bubbleBackground);
                int textColor;
                if (theme.isCustom()) {
                    textColor = isOwnMessage ? theme.outgoingTextColor : theme.incomingTextColor;
                } else {
                    textColor = ContextCompat.getColor(
                            itemView.getContext(),
                            isOwnMessage ? R.color.on_message_outgoing : R.color.on_surface
                    );
                }
                messageText.setTextColor(textColor);
                messageText.setText(getMessageText(message));
                messageImage.setOnLongClickListener(null);
                messageText.setOnClickListener(view -> {
                    if ("FILE".equals(message.type) && message.mediaUrl != null) {
                        openMedia(message);
                    } else if ("AUDIO".equals(message.type) && message.mediaUrl != null) {
                        playAudio(message);
                    } else if ("LOCATION".equals(message.type)
                            && message.latitude != null
                            && message.longitude != null) {
                        openLocation(message.latitude, message.longitude);
                    } else {
                        adapter.toggleTimestamp(message);
                    }
                });
            }
        }

        private void openMedia(MessageDto message) {
            mediaContentLoader.openFile(activity, message.mediaUrl, message.mimeType, error ->
                    Toast.makeText(
                            activity,
                            R.string.media_open_error,
                            Toast.LENGTH_LONG
                    ).show()
            );
        }

        private void playAudio(MessageDto message) {
            mediaContentLoader.toggleAudioPlayback(activity, message.mediaUrl, error ->
                    Toast.makeText(
                            activity,
                            R.string.voice_play_error,
                            Toast.LENGTH_LONG
                    ).show()
            );
        }

        private void openLocation(double latitude, double longitude) {
            String geoUri = String.format(
                    Locale.US,
                    "geo:%f,%f?q=%f,%f",
                    latitude,
                    longitude,
                    latitude,
                    longitude
            );
            Intent mapIntent = new Intent(Intent.ACTION_VIEW, Uri.parse(geoUri));
            try {
                activity.startActivity(mapIntent);
            } catch (ActivityNotFoundException error) {
                String webUrl = String.format(
                        Locale.US,
                        "https://maps.google.com/?q=%f,%f",
                        latitude,
                        longitude
                );
                try {
                    activity.startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(webUrl)));
                } catch (ActivityNotFoundException fallbackError) {
                    Toast.makeText(
                            activity,
                            R.string.location_open_error,
                            Toast.LENGTH_LONG
                    ).show();
                }
            }
        }

        private String getMessageText(MessageDto message) {
            if ("TEXT".equals(message.type) && message.text != null) {
                return message.text;
            }
            if ("IMAGE".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_image_preview);
            }
            if ("AUDIO".equals(message.type)) {
                if (message.durationMs != null && message.durationMs > 0) {
                    return itemView.getContext().getString(
                            R.string.message_audio_format,
                            formatDurationMs(message.durationMs)
                    );
                }
                return itemView.getContext().getString(R.string.message_audio_preview);
            }
            if ("FILE".equals(message.type)) {
                return message.fileName == null
                        ? itemView.getContext().getString(R.string.message_file_preview)
                        : message.fileName;
            }
            if ("LOCATION".equals(message.type)) {
                if (message.latitude != null && message.longitude != null) {
                    return itemView.getContext().getString(
                            R.string.message_location_format,
                            message.latitude,
                            message.longitude
                    );
                }
                return itemView.getContext().getString(R.string.message_location_preview);
            }
            return itemView.getContext().getString(R.string.message_unknown_preview);
        }
    }

    static String formatDurationMs(long durationMs) {
        long totalSeconds = Math.max(0L, durationMs / 1000L);
        long minutes = totalSeconds / 60L;
        long seconds = totalSeconds % 60L;
        return String.format(Locale.US, "%d:%02d", minutes, seconds);
    }
}
