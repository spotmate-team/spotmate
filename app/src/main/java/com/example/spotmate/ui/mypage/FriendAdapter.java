package com.example.spotmate.ui.mypage;

import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.recyclerview.widget.RecyclerView;

import com.example.spotmate.R;

import java.util.List;

public class FriendAdapter
        extends RecyclerView.Adapter<FriendAdapter.FriendViewHolder> {

    private final List<Friend> friendList;

    public FriendAdapter(List<Friend> friendList) {
        this.friendList = friendList;
    }

    @NonNull
    @Override
    public FriendViewHolder onCreateViewHolder(
            @NonNull ViewGroup parent, int viewType) {

        View view = LayoutInflater.from(parent.getContext())
                .inflate(R.layout.item_mypage_friend, parent, false);

        return new FriendViewHolder(view);
    }

    @Override
    public void onBindViewHolder(
            @NonNull FriendViewHolder holder, int position) {

        Friend friend = friendList.get(position);

        holder.friendId.setText(friend.getFriendId());

        // 프로필 이미지가 아직 연결되지 않았을 때 사용할 기본 이미지
        holder.profileImage.setImageResource(
                R.drawable.bg_friend_profile
        );
    }

    @Override
    public int getItemCount() {
        return friendList.size();
    }

    static class FriendViewHolder extends RecyclerView.ViewHolder {

        ImageView profileImage;
        TextView friendId;

        public FriendViewHolder(@NonNull View itemView) {
            super(itemView);

            profileImage = itemView.findViewById(R.id.iv_friend_profile);
            friendId = itemView.findViewById(R.id.tv_friend_id);
        }
    }
}