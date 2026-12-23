package vn.edu.course.chat.ui.chat;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;

import vn.edu.course.chat.R;
import vn.edu.course.chat.data.remote.dto.MessageDto;

public final class MessageSearchAdapter
        extends RecyclerView.Adapter<MessageSearchAdapter.ViewHolder> {

    public interface OnMessageClickListener {
        void onMessageClick(MessageDto message);
    }

    private final List<MessageDto> items = new ArrayList<>();
    private final OnMessageClickListener listener;

    public MessageSearchAdapter(OnMessageClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<MessageDto> messages) {
        items.clear();
        if (messages != null) {
            items.addAll(messages);
        }
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_message_search, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        holder.bind(items.get(position), listener);
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static final class ViewHolder extends RecyclerView.ViewHolder {
        private final TextView contentText;
        private final TextView timeText;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            contentText = itemView.findViewById(R.id.search_message_content);
            timeText = itemView.findViewById(R.id.search_message_time);
        }

        void bind(MessageDto message, OnMessageClickListener listener) {
            String snippet;
            if (message.text != null && !message.text.trim().isEmpty()) {
                snippet = message.text.trim();
            } else if (message.fileName != null && !message.fileName.trim().isEmpty()) {
                snippet = message.fileName.trim();
            } else {
                snippet = itemView.getContext().getString(R.string.message_unknown_preview);
            }
            contentText.setText(snippet);
            if (message.serverTimeMs > 0) {
                String formatted = new SimpleDateFormat("HH:mm · dd/MM/yyyy", Locale.getDefault())
                        .format(new Date(message.serverTimeMs));
                timeText.setText(formatted);
                timeText.setVisibility(View.VISIBLE);
            } else {
                timeText.setVisibility(View.GONE);
            }
            itemView.setOnClickListener(view -> listener.onMessageClick(message));
        }
    }
}
