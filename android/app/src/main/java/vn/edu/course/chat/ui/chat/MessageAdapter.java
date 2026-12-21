package vn.edu.course.chat.ui.chat;

import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.MessageDto;

public final class MessageAdapter extends RecyclerView.Adapter<MessageAdapter.MessageViewHolder> {
    private final List<MessageDto> messages = new ArrayList<>();
    private String currentUserId;

    @NonNull
    @Override
    public MessageViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message, parent, false);
        return new MessageViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull MessageViewHolder holder, int position) {
        holder.bind(messages.get(position), currentUserId);
    }

    @Override
    public int getItemCount() {
        return messages.size();
    }

    public void setMessages(List<MessageDto> items, String userId) {
        messages.clear();
        messages.addAll(items);
        currentUserId = userId;
        notifyDataSetChanged();
    }

    static final class MessageViewHolder extends RecyclerView.ViewHolder {
        private final LinearLayout row;
        private final TextView messageText;

        MessageViewHolder(@NonNull View itemView) {
            super(itemView);
            row = itemView.findViewById(R.id.message_row);
            messageText = itemView.findViewById(R.id.message_text);
        }

        void bind(MessageDto message, String currentUserId) {
            boolean isOwnMessage = currentUserId != null
                    && currentUserId.equals(message.senderId);
            row.setGravity(isOwnMessage ? Gravity.END : Gravity.START);

            int backgroundColor = ContextCompat.getColor(
                    itemView.getContext(),
                    isOwnMessage ? R.color.message_outgoing : R.color.message_incoming
            );
            GradientDrawable bubble = new GradientDrawable();
            bubble.setColor(backgroundColor);
            bubble.setCornerRadius(
                    itemView.getResources().getDimension(R.dimen.message_bubble_corner_radius)
            );
            messageText.setBackground(bubble);
            messageText.setText(getMessageText(message));
            messageText.setTextColor(Color.BLACK);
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
