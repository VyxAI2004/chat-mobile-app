package vn.edu.course.chat.ui.chat;

import android.app.Activity;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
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

import java.util.ArrayList;
import java.util.List;

import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.MessageDto;

public final class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MessageViewHolder> {
    private final List<MessageDto> messages = new ArrayList<>();
    private final Activity activity;
    private final MediaContentLoader mediaContentLoader;
    private final boolean groupConversation;
    private String currentUserId;
    private String latestOwnMessageId;
    private boolean peerRepliedAfterLatestOwnMessage;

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
    public MessageViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message, parent, false);
        return new MessageViewHolder(
                itemView,
                activity,
                mediaContentLoader,
                groupConversation
        );
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        MessageDto message = messages.get(position);
        holder.bind(
                message,
                currentUserId,
                !groupConversation
                        && !peerRepliedAfterLatestOwnMessage
                        && message.id != null
                        && message.id.equals(latestOwnMessageId)
        );
    }

    @Override
    public int getItemCount() {
        return messages.size();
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
        notifyDataSetChanged();
    }

    static final class MessageViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout row;
        private final TextView messageText;
        private final TextView receiptStatus;
        private final ImageView messageImage;
        private final Activity activity;
        private final MediaContentLoader mediaContentLoader;
        private final boolean groupConversation;

        MessageViewHolder(
                @NonNull View itemView,
                Activity activity,
                MediaContentLoader mediaContentLoader,
                boolean groupConversation
        ) {
            super(itemView);
            row = itemView.findViewById(R.id.message_row);
            messageText = itemView.findViewById(R.id.message_text);
            messageImage = itemView.findViewById(R.id.message_image);
            receiptStatus = itemView.findViewById(R.id.message_receipt_status);
            this.activity = activity;
            this.mediaContentLoader = mediaContentLoader;
            this.groupConversation = groupConversation;
        }

        void bind(
                MessageDto message,
                String currentUserId,
                boolean isLatestOwnMessage
        ) {
            boolean isOwnMessage = currentUserId != null
                    && currentUserId.equals(message.senderId);
            row.setGravity(isOwnMessage ? Gravity.END : Gravity.START);

            int backgroundColor = ContextCompat.getColor(
                    itemView.getContext(),
                    isOwnMessage ? R.color.message_outgoing : R.color.message_incoming
            );
            boolean showReceipt = !groupConversation
                    && isOwnMessage
                    && isLatestOwnMessage;
            receiptStatus.setVisibility(showReceipt ? View.VISIBLE : View.GONE);
            if (showReceipt) {
                receiptStatus.setText(message.readByPeer
                        ? R.string.message_read
                        : R.string.message_sent);
            }
            GradientDrawable bubble = new GradientDrawable();
            bubble.setColor(backgroundColor);
            bubble.setCornerRadius(
                    itemView.getResources().getDimension(R.dimen.message_bubble_corner_radius)
            );
            messageText.setOnClickListener(null);
            messageImage.setOnClickListener(null);
            if ("IMAGE".equals(message.type) && message.mediaUrl != null) {
                messageText.setVisibility(View.GONE);
                messageImage.setVisibility(View.VISIBLE);
                messageImage.setBackground(bubble);
                mediaContentLoader.loadImage(message.mediaUrl, messageImage);
                messageImage.setOnClickListener(view -> openMedia(message));
            } else {
                messageImage.setVisibility(View.GONE);
                messageText.setVisibility(View.VISIBLE);
                messageText.setBackground(bubble);
                messageText.setText(getMessageText(message));
                messageText.setTextColor(Color.BLACK);
                if ("FILE".equals(message.type) && message.mediaUrl != null) {
                    messageText.setOnClickListener(view -> openMedia(message));
                }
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

        private String getMessageText(MessageDto message) {
            if ("TEXT".equals(message.type) && message.text != null) {
                return message.text;
            }
            if ("IMAGE".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_image_preview);
            }
            if ("AUDIO".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_audio_preview);
            }
            if ("FILE".equals(message.type)) {
                return message.fileName == null
                        ? itemView.getContext().getString(R.string.message_file_preview)
                        : message.fileName;
            }
            if ("LOCATION".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_location_preview);
            }
            return itemView.getContext().getString(R.string.message_unknown_preview);
        }
    }
}
