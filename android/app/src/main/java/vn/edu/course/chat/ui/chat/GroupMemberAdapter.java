package vn.edu.course.chat.ui.chat;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.util.ArrayList;
import java.util.List;

import vn.edu.course.chat.ChatApp;
import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.ConversationMemberDto;
import vn.edu.course.chat.ui.inbox.ConversationTitle;

public final class GroupMemberAdapter
        extends RecyclerView.Adapter<GroupMemberAdapter.MemberViewHolder> {

    public interface OnRemoveMemberListener {
        void onRemoveMember(ConversationMemberDto member);
    }

    private final List<ConversationMemberDto> members = new ArrayList<>();
    private final OnRemoveMemberListener removeListener;
    private String currentUserId;
    private boolean currentUserIsOwner;

    public GroupMemberAdapter(OnRemoveMemberListener removeListener) {
        this.removeListener = removeListener;
    }

    public void setMembers(
            List<ConversationMemberDto> items,
            String currentUserId
    ) {
        this.members.clear();
        if (items != null) {
            this.members.addAll(items);
        }
        this.currentUserId = currentUserId;
        this.currentUserIsOwner = false;
        if (currentUserId != null) {
            for (ConversationMemberDto member : this.members) {
                if (currentUserId.equals(member.userId) && member.isOwner()) {
                    this.currentUserIsOwner = true;
                    break;
                }
            }
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public MemberViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_group_member, parent, false);
        return new MemberViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull MemberViewHolder holder, int position) {
        ConversationMemberDto member = members.get(position);
        Context context = holder.itemView.getContext();
        String name = member.displayName != null && !member.displayName.trim().isEmpty()
                ? member.displayName.trim()
                : (member.phone != null ? member.phone : "");
        boolean isSelf = currentUserId != null && currentUserId.equals(member.userId);
        holder.name.setText(isSelf
                ? context.getString(R.string.group_member_you_format, name)
                : name);

        StringBuilder meta = new StringBuilder();
        if (member.isOwner()) {
            meta.append(context.getString(R.string.group_role_owner));
        }
        if (member.phone != null && !member.phone.trim().isEmpty()) {
            if (meta.length() > 0) {
                meta.append(" · ");
            }
            meta.append(member.phone.trim());
        }
        holder.meta.setText(meta.toString());
        holder.meta.setVisibility(meta.length() > 0 ? View.VISIBLE : View.GONE);

        holder.avatar.setText(ConversationTitle.getInitials(name));
        ((ChatApp) context.getApplicationContext()).getAvatarLoader()
                .loadAvatar(member.avatarUrl, holder.avatarImage, holder.avatar);

        boolean canRemove = currentUserIsOwner && !member.isOwner();
        holder.removeButton.setVisibility(canRemove ? View.VISIBLE : View.GONE);
        holder.removeButton.setOnClickListener(view -> {
            if (removeListener != null) {
                removeListener.onRemoveMember(member);
            }
        });
    }

    @Override
    public int getItemCount() {
        return members.size();
    }

    static final class MemberViewHolder extends RecyclerView.ViewHolder {
        final TextView avatar;
        final ImageView avatarImage;
        final TextView name;
        final TextView meta;
        final Button removeButton;

        MemberViewHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.group_member_avatar);
            avatarImage = itemView.findViewById(R.id.group_member_avatar_image);
            name = itemView.findViewById(R.id.group_member_name);
            meta = itemView.findViewById(R.id.group_member_meta);
            removeButton = itemView.findViewById(R.id.group_member_remove_button);
        }
    }
}
