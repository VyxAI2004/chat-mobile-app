package vn.edu.course.chat.ui.inbox;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Calendar;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;
import vn.edu.course.chat.data.remote.dto.MessagePreviewDto;
import vn.edu.course.chat.ui.call.CallLogFormatter;

public final class ConversationAdapter
        extends RecyclerView.Adapter<ConversationAdapter.ConversationViewHolder> {
    private final OnConversationClickListener clickListener;
    private final List<ConversationListItemDto> conversations = new ArrayList<>();

    public ConversationAdapter(OnConversationClickListener clickListener) {
        this.clickListener = clickListener;
    }

    @NonNull
    @Override
    public ConversationViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_conversation, parent, false);
        return new ConversationViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(
            @NonNull ConversationViewHolder holder,
            int position
    ) {
        ConversationListItemDto conversation = conversations.get(position);
        holder.bind(conversation);
        holder.itemView.setOnClickListener(view -> clickListener.onConversationClick(conversation));
    }

    @Override
    public int getItemCount() {
        return conversations.size();
    }

    public void setConversations(List<ConversationListItemDto> items) {
        conversations.clear();
        conversations.addAll(items);
        notifyDataSetChanged();
    }

    public interface OnConversationClickListener {
        void onConversationClick(ConversationListItemDto conversation);
    }

    static final class ConversationViewHolder extends RecyclerView.ViewHolder {
        private final TextView avatarInitials;
        private final ImageView avatarImage;
        private final View onlineDot;
        private final TextView title;
        private final TextView preview;
        private final TextView time;
        private final TextView unreadCount;

        ConversationViewHolder(@NonNull View itemView) {
            super(itemView);
            avatarInitials = itemView.findViewById(R.id.conversation_avatar_initials);
            avatarImage = itemView.findViewById(R.id.conversation_avatar_image);
            onlineDot = itemView.findViewById(R.id.conversation_online_dot);
            title = itemView.findViewById(R.id.conversation_title);
            preview = itemView.findViewById(R.id.conversation_preview);
            time = itemView.findViewById(R.id.conversation_time);
            unreadCount = itemView.findViewById(R.id.conversation_unread_count);
        }

        void bind(ConversationListItemDto conversation) {
            String conversationName = ConversationTitle.getTitle(
                    conversation,
                    itemView.getContext().getString(R.string.conversation_direct),
                    itemView.getContext().getString(R.string.conversation_untitled_group)
            );
            avatarInitials.setText(ConversationTitle.getInitials(conversationName));
            String avatarUrl = conversation.peerUser != null ? conversation.peerUser.avatarUrl : null;
            ((ChatApp) itemView.getContext().getApplicationContext())
                    .getAvatarLoader()
                    .loadAvatar(avatarUrl, avatarImage, avatarInitials);
            onlineDot.setVisibility(
                    "GROUP".equals(conversation.type) ? View.GONE : View.VISIBLE
            );
            title.setText(ConversationTitle.getDisplayTitle(
                    conversation,
                    itemView.getContext().getString(R.string.conversation_direct),
                    itemView.getContext().getString(R.string.conversation_untitled_group),
                    itemView.getContext().getString(R.string.group_title_format)
            ));

            preview.setText(getPreview(conversation.lastMessage));
            preview.setTextColor(ContextCompat.getColor(
                    itemView.getContext(),
                    conversation.unreadCount > 0
                            ? R.color.on_surface
                            : R.color.on_surface_variant
            ));
            String conversationTime = formatConversationTime(conversation.lastMessage);
            time.setText(conversationTime);
            time.setVisibility(conversationTime.isEmpty() ? View.GONE : View.VISIBLE);
            if (conversation.unreadCount > 0) {
                unreadCount.setText(String.valueOf(conversation.unreadCount));
                unreadCount.setVisibility(View.VISIBLE);
            } else {
                unreadCount.setVisibility(View.GONE);
            }
        }

        private String formatConversationTime(MessagePreviewDto message) {
            if (message == null || message.serverTimeMs <= 0) {
                return "";
            }
            Date date = new Date(message.serverTimeMs);
            Calendar now = Calendar.getInstance();
            Calendar sent = Calendar.getInstance();
            sent.setTime(date);
            if (now.get(Calendar.YEAR) == sent.get(Calendar.YEAR)
                    && now.get(Calendar.DAY_OF_YEAR) == sent.get(Calendar.DAY_OF_YEAR)) {
                return new SimpleDateFormat("HH:mm", Locale.getDefault()).format(date);
            }
            now.add(Calendar.DAY_OF_YEAR, -1);
            if (now.get(Calendar.YEAR) == sent.get(Calendar.YEAR)
                    && now.get(Calendar.DAY_OF_YEAR) == sent.get(Calendar.DAY_OF_YEAR)) {
                return itemView.getContext().getString(R.string.conversation_time_yesterday);
            }
            return new SimpleDateFormat("dd/MM", Locale.getDefault()).format(date);
        }

        private String getPreview(MessagePreviewDto message) {
            if (message == null) {
                return itemView.getContext().getString(R.string.conversation_no_messages);
            }
            if ("TEXT".equals(message.type) && message.text != null && !message.text.isEmpty()) {
                if (CallLogFormatter.isCallLog(message.text)) {
                    return CallLogFormatter.formatInboxPreview(
                            itemView.getContext(),
                            message.text
                    );
                }
                return message.text;
            }
            if ("IMAGE".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_image_preview);
            }
            if ("AUDIO".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_audio_preview);
            }
            if ("FILE".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_file_preview);
            }
            if ("LOCATION".equals(message.type)) {
                return itemView.getContext().getString(R.string.message_location_preview);
            }
            return itemView.getContext().getString(R.string.message_unknown_preview);
        }
    }
}
