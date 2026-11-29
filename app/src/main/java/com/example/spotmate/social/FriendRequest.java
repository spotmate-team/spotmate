package com.example.spotmate.social;

/** A friend request shown on the friend request screen. */
public class FriendRequest {

    public enum Direction {
        /** Someone asked me; I can accept or decline. */
        RECEIVED,
        /** I asked someone; waiting for their answer. */
        SENT
    }

    public final String uid;
    public final String nickname;
    public final Direction direction;

    public FriendRequest(String uid, String nickname, Direction direction) {
        this.uid = uid;
        this.nickname = nickname;
        this.direction = direction;
    }
}
