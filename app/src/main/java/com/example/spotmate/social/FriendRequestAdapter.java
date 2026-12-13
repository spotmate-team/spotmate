package com.example.spotmate.social;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.spotmate.R;

import java.util.ArrayList;
import java.util.List;

public class FriendRequestAdapter extends RecyclerView.Adapter<FriendRequestAdapter.ViewHolder> {

    public interface OnRequestActionListener {
        void onAccept(FriendRequest request);

        void onDecline(FriendRequest request);
    }

    private static final int[] AVATARS = {
            R.drawable.bg_avatar_green,
            R.drawable.bg_avatar_yellow,
            R.drawable.bg_avatar_orange,
            R.drawable.bg_avatar_blue,
    };

    private final List<FriendRequest> items = new ArrayList<>();
    private final OnRequestActionListener listener;

    public FriendRequestAdapter(OnRequestActionListener listener) {
        this.listener = listener;
    }

    public void setItems(List<FriendRequest> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_friend_request, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        FriendRequest request = items.get(position);
        holder.nickname.setText(request.nickname);
        int index = Math.floorMod(request.uid.hashCode(), AVATARS.length);
        holder.avatar.setBackgroundResource(AVATARS[index]);

        boolean received = request.direction == FriendRequest.Direction.RECEIVED;
        holder.acceptButton.setVisibility(received ? View.VISIBLE : View.GONE);
        holder.declineButton.setVisibility(received ? View.VISIBLE : View.GONE);
        holder.pendingLabel.setVisibility(received ? View.GONE : View.VISIBLE);
        holder.acceptButton.setOnClickListener(v -> listener.onAccept(request));
        holder.declineButton.setOnClickListener(v -> listener.onDecline(request));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final View avatar;
        final TextView nickname;
        final View acceptButton;
        final View declineButton;
        final View pendingLabel;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.avatar);
            nickname = itemView.findViewById(R.id.nickname);
            acceptButton = itemView.findViewById(R.id.accept_button);
            declineButton = itemView.findViewById(R.id.decline_button);
            pendingLabel = itemView.findViewById(R.id.pending_label);
        }
    }
}
