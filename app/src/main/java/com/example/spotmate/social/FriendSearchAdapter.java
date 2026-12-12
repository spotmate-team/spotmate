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

public class FriendSearchAdapter extends RecyclerView.Adapter<FriendSearchAdapter.ViewHolder> {

    public interface OnAddClickListener {
        void onAddClick(UserProfile user);
    }

    private static final int[] AVATARS = {
            R.drawable.bg_avatar_green,
            R.drawable.bg_avatar_yellow,
            R.drawable.bg_avatar_orange,
            R.drawable.bg_avatar_blue,
    };

    private final List<UserProfile> items = new ArrayList<>();
    private final OnAddClickListener listener;

    public FriendSearchAdapter(OnAddClickListener listener) {
        this.listener = listener;
    }

    public void setItems(List<UserProfile> newItems) {
        items.clear();
        items.addAll(newItems);
        notifyDataSetChanged();
    }

    @NonNull
    @Override
    public ViewHolder onCreateViewHolder(@NonNull ViewGroup parent, int viewType) {
        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_friend_search, parent, false);
        return new ViewHolder(view);
    }

    @Override
    public void onBindViewHolder(@NonNull ViewHolder holder, int position) {
        UserProfile user = items.get(position);
        holder.nickname.setText(user.nickname);
        // The design gives every user a different gradient; derive one from the uid so it stays stable.
        int index = Math.floorMod(user.uid.hashCode(), AVATARS.length);
        holder.avatar.setBackgroundResource(AVATARS[index]);
        holder.addButton.setOnClickListener(v -> listener.onAddClick(user));
    }

    @Override
    public int getItemCount() {
        return items.size();
    }

    static class ViewHolder extends RecyclerView.ViewHolder {
        final View avatar;
        final TextView nickname;
        final View addButton;

        ViewHolder(@NonNull View itemView) {
            super(itemView);
            avatar = itemView.findViewById(R.id.avatar);
            nickname = itemView.findViewById(R.id.nickname);
            addButton = itemView.findViewById(R.id.add_button);
        }
    }
}
