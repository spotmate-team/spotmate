package com.example.spotmate.ui.mypage;

public class Friend {

    private String uid;
    private String friendId;
    private String nickname;
    private String profileImageUrl;

    public Friend(String uid, String friendId,
                  String nickname, String profileImageUrl) {
        this.uid = uid;
        this.friendId = friendId;
        this.nickname = nickname;
        this.profileImageUrl = profileImageUrl;
    }

    public String getUid() {
        return uid;
    }

    public String getFriendId() {
        return friendId;
    }

    public String getNickname() {
        return nickname;
    }

    public String getProfileImageUrl() {
        return profileImageUrl;
    }
}