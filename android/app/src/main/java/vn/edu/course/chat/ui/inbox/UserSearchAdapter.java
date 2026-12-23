package vn.edu.course.chat.ui.inbox;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.CheckBox;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.UserDto;

public final class UserSearchAdapter
        extends RecyclerView.Adapter<UserSearchAdapter.UserViewHolder> {
    private final OnUserClickListener clickListener;
    private final List<UserDto> users = new ArrayList<>();
    private final Set<String> selectedUserIds = new HashSet<>();
    private boolean selectionMode;

    public UserSearchAdapter(OnUserClickListener clickListener) {
        this.clickListener = clickListener;
    }

    @NonNull
    @Override
    public UserViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent,
            int viewType
    ) {
        View itemView = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_user_search, parent, false);
        return new UserViewHolder(itemView);
    }

    @Override
    public void onBindViewHolder(@NonNull UserViewHolder holder, int position) {
        UserDto user = users.get(position);
        holder.bind(user, selectionMode, selectedUserIds.contains(user.id));
        holder.itemView.setOnClickListener(view -> clickListener.onUserClick(user));
    }

    @Override
    public int getItemCount() {
        return users.size();
    }

    public void setUsers(List<UserDto> results) {
        users.clear();
        users.addAll(results);
        notifyDataSetChanged();
    }

    public void setSelectionMode(boolean selectionMode, Set<String> selectedIds) {
        this.selectionMode = selectionMode;
        selectedUserIds.clear();
        selectedUserIds.addAll(selectedIds);
        notifyDataSetChanged();
    }

    public interface OnUserClickListener {
        void onUserClick(UserDto user);
    }

    static final class UserViewHolder extends RecyclerView.ViewHolder {
        private final TextView avatarInitials;
        private final ImageView avatarImage;
        private final TextView displayName;
        private final TextView phone;
        private final MaterialButton chatButton;
        private final CheckBox selected;

        UserViewHolder(@NonNull View itemView) {
            super(itemView);
            avatarInitials = itemView.findViewById(R.id.user_avatar_initials);
            avatarImage = itemView.findViewById(R.id.user_avatar_image);
            displayName = itemView.findViewById(R.id.user_display_name);
            phone = itemView.findViewById(R.id.user_phone);
            chatButton = itemView.findViewById(R.id.user_chat_button);
            selected = itemView.findViewById(R.id.user_selected);
        }

        void bind(UserDto user, boolean selectionMode, boolean isSelected) {
            avatarInitials.setText(ConversationTitle.getInitials(user.displayName));
            ((ChatApp) itemView.getContext().getApplicationContext())
                    .getAvatarLoader()
                    .loadAvatar(user.avatarUrl, avatarImage, avatarInitials);
            chatButton.setContentDescription(user.displayName);
            displayName.setText(user.displayName);
            if (user.phone == null || user.phone.trim().isEmpty()) {
                phone.setVisibility(View.GONE);
            } else {
                phone.setText(user.phone);
                phone.setVisibility(View.VISIBLE);
            }
            selected.setVisibility(selectionMode ? View.VISIBLE : View.GONE);
            selected.setChecked(isSelected);
        }
    }
}
