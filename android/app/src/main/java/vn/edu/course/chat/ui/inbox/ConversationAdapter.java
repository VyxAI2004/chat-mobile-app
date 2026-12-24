package vn.edu.course.chat.ui.inbox;

import android.annotation.SuppressLint;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import android.view.ViewGroup;
import android.view.ViewParent;
import android.widget.Button;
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
    private final OnConversationSwipeActionListener swipeActionListener;
    private final List<ConversationListItemDto> conversations = new ArrayList<>();
    private String currentUserId;
    private String openedConversationId;
    private View openedForeground;

    public ConversationAdapter(OnConversationClickListener clickListener) {
        this(clickListener, null);
    }

    public ConversationAdapter(
            OnConversationClickListener clickListener,
            OnConversationSwipeActionListener swipeActionListener
    ) {
        this.clickListener = clickListener;
        this.swipeActionListener = swipeActionListener;
    }

    public void setCurrentUserId(String userId) {
        this.currentUserId = userId;
        notifyDataSetChanged();
    }

    public void closeOpenedItem() {
        if (openedForeground != null) {
            openedForeground.animate().translationX(0f).setDuration(150).start();
            openedForeground = null;
        }
        openedConversationId = null;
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
        holder.bind(conversation, currentUserId);
        bindSwipeBehavior(holder, conversation);
    }

    @SuppressLint("ClickableViewAccessibility")
    private void bindSwipeBehavior(
            ConversationViewHolder holder,
            ConversationListItemDto conversation
    ) {
        View foreground = holder.foreground;
        View swipeActions = holder.swipeActions;
        foreground.animate().cancel();
        if (openedForeground == foreground) {
            openedForeground = null;
        }
        boolean isOpened = conversation.id != null
                && conversation.id.equals(openedConversationId);
        if (isOpened) {
            openedForeground = foreground;
            swipeActions.post(() -> {
                if (conversation.id.equals(openedConversationId)) {
                    foreground.setTranslationX(-getRevealWidth(swipeActions));
                }
            });
        } else {
            foreground.setTranslationX(0f);
        }

        holder.detailButton.setOnClickListener(view -> {
            closeOpenedItem();
            if (swipeActionListener != null) {
                swipeActionListener.onDetailClick(conversation);
            }
        });
        holder.deleteButton.setOnClickListener(view -> {
            closeOpenedItem();
            if (swipeActionListener != null) {
                swipeActionListener.onDeleteGroupClick(conversation);
            }
        });

        int touchSlop = ViewConfiguration.get(foreground.getContext()).getScaledTouchSlop();
        foreground.setOnTouchListener(new View.OnTouchListener() {
            private float downRawX;
            private float downRawY;
            private float startTranslationX;
            private boolean dragging;

            @Override
            public boolean onTouch(View view, MotionEvent event) {
                switch (event.getActionMasked()) {
                    case MotionEvent.ACTION_DOWN:
                        downRawX = event.getRawX();
                        downRawY = event.getRawY();
                        startTranslationX = view.getTranslationX();
                        dragging = false;
                        if (openedForeground != null && openedForeground != view) {
                            closeOpenedItem();
                        }
                        return true;
                    case MotionEvent.ACTION_MOVE: {
                        float dx = event.getRawX() - downRawX;
                        float dy = event.getRawY() - downRawY;
                        if (!dragging && Math.abs(dx) > touchSlop && Math.abs(dx) > Math.abs(dy)) {
                            dragging = true;
                            ViewParent parent = view.getParent();
                            if (parent != null) {
                                parent.requestDisallowInterceptTouchEvent(true);
                            }
                        }
                        if (dragging) {
                            float maxReveal = getRevealWidth(swipeActions);
                            float targetX = Math.max(-maxReveal, Math.min(0f, startTranslationX + dx));
                            view.setTranslationX(targetX);
                            return true;
                        }
                        return false;
                    }
                    case MotionEvent.ACTION_UP:
                    case MotionEvent.ACTION_CANCEL: {
                        ViewParent parent = view.getParent();
                        if (parent != null) {
                            parent.requestDisallowInterceptTouchEvent(false);
                        }
                        if (dragging) {
                            float maxReveal = getRevealWidth(swipeActions);
                            boolean shouldOpen = view.getTranslationX() < -maxReveal * 0.35f;
                            float targetX = shouldOpen ? -maxReveal : 0f;
                            view.animate().translationX(targetX).setDuration(150).start();
                            if (shouldOpen) {
                                openedConversationId = conversation.id;
                                openedForeground = view;
                            } else if (openedForeground == view) {
                                openedConversationId = null;
                                openedForeground = null;
                            }
                            dragging = false;
                            return true;
                        }
                        if (event.getActionMasked() == MotionEvent.ACTION_UP) {
                            if (view.getTranslationX() < -1f) {
                                closeOpenedItem();
                            } else {
                                clickListener.onConversationClick(conversation);
                            }
                        }
                        return true;
                    }
                    default:
                        return false;
                }
            }
        });
    }

    private float getRevealWidth(View swipeActions) {
        int measured = swipeActions.getWidth();
        if (measured > 0) {
            return measured;
        }
        float density = swipeActions.getResources().getDisplayMetrics().density;
        boolean hasDelete = swipeActions.findViewById(R.id.conversation_action_delete)
                .getVisibility() == View.VISIBLE;
        return (hasDelete ? 182f : 88f) * density;
    }

    @Override
    public int getItemCount() {
        return conversations.size();
    }

    public void setConversations(List<ConversationListItemDto> items) {
        openedForeground = null;
        openedConversationId = null;
        conversations.clear();
        conversations.addAll(items);
        notifyDataSetChanged();
    }

    public interface OnConversationClickListener {
        void onConversationClick(ConversationListItemDto conversation);
    }

    public interface OnConversationSwipeActionListener {
        void onDetailClick(ConversationListItemDto conversation);

        void onDeleteGroupClick(ConversationListItemDto conversation);
    }

    static final class ConversationViewHolder extends RecyclerView.ViewHolder {
        final View foreground;
        final View swipeActions;
        final Button detailButton;
        final Button deleteButton;
        private final TextView avatarInitials;
        private final ImageView avatarImage;
        private final View onlineDot;
        private final TextView title;
        private final TextView preview;
        private final TextView time;
        private final TextView unreadCount;

        ConversationViewHolder(@NonNull View itemView) {
            super(itemView);
            foreground = itemView.findViewById(R.id.conversation_foreground);
            swipeActions = itemView.findViewById(R.id.conversation_swipe_actions);
            detailButton = itemView.findViewById(R.id.conversation_action_detail);
            deleteButton = itemView.findViewById(R.id.conversation_action_delete);
            avatarInitials = itemView.findViewById(R.id.conversation_avatar_initials);
            avatarImage = itemView.findViewById(R.id.conversation_avatar_image);
            onlineDot = itemView.findViewById(R.id.conversation_online_dot);
            title = itemView.findViewById(R.id.conversation_title);
            preview = itemView.findViewById(R.id.conversation_preview);
            time = itemView.findViewById(R.id.conversation_time);
            unreadCount = itemView.findViewById(R.id.conversation_unread_count);
        }

        void bind(ConversationListItemDto conversation, String currentUserId) {
            boolean isGroup = "GROUP".equals(conversation.type);
            deleteButton.setVisibility(isGroup ? View.VISIBLE : View.GONE);
            if (isGroup) {
                boolean isOwner = currentUserId == null
                        || currentUserId.equals(conversation.createdBy);
                deleteButton.setText(isOwner
                        ? R.string.conversation_action_delete_group
                        : R.string.conversation_action_leave_group);
            }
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
                    isGroup ? View.GONE : View.VISIBLE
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
            if (message.recalled) {
                return itemView.getContext().getString(R.string.message_recalled_preview);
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
