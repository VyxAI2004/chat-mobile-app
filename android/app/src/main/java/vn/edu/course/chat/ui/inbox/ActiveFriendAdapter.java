package vn.edu.course.chat.ui.inbox;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.ConversationListItemDto;

public final class ActiveFriendAdapter
        extends RecyclerView.Adapter<ActiveFriendAdapter.ActiveFriendViewHolder> {
    private final ConversationAdapter.OnConversationClickListener clickListener;
    private final List<ConversationListItemDto> conversations = new ArrayList<>();

    public ActiveFriendAdapter(ConversationAdapter.OnConversationClickListener clickListener) {
        this.clickListener = clickListener;
    }

    @NonNull
    @Override
    public ActiveFriendViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_active_friend, parent, false);
        return new ActiveFriendViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull ActiveFriendViewHolder holder, int position) {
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

    static final class ActiveFriendViewHolder extends RecyclerView.ViewHolder {
        private final TextView avatar;
        private final ImageView avatarImage;
        private final TextView name;

        ActiveFriendViewHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.active_friend_avatar);
            avatarImage = itemView.findViewById(R.id.active_friend_avatar_image);
            name = itemView.findViewById(R.id.active_friend_name);
        }

        void bind(ConversationListItemDto conversation) {
            String friendName = ConversationTitle.getTitle(
                    conversation,
                    itemView.getContext().getString(R.string.conversation_direct),
                    itemView.getContext().getString(R.string.conversation_untitled_group)
            );
            avatar.setText(ConversationTitle.getInitials(friendName));
            String avatarUrl = conversation.peerUser != null ? conversation.peerUser.avatarUrl : null;
            ((ChatApp) itemView.getContext().getApplicationContext())
                    .getAvatarLoader()
                    .loadAvatar(avatarUrl, avatarImage, avatar);
            name.setText(friendName);
        }
    }
}
