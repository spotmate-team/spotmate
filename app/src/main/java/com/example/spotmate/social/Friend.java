package com.example.spotmate.social;

import com.google.firebase.Timestamp;

/**
 * One friendship as seen from one side: users/{uid}/friends/{friendUid}.
 *
 * <p>A friendship is stored twice (once under each user) so that each person can list their own
 * friends with a single query. {@link FriendRepository} always writes and deletes both copies
 * together.
 */
public class Friend {

    public static final String COLLECTION = "friends";
    public static final String FIELD_NICKNAME = "nickname";
    public static final String FIELD_CREATED_AT = "createdAt";

    /** The friend's uid (also the document id). */
    public final String uid;
    /** The friend's nickname when the friendship was created, so lists need no extra lookup. */
    public final String nickname;
    public final Timestamp createdAt;

    public Friend(String uid, String nickname, Timestamp createdAt) {
        this.uid = uid;
        this.nickname = nickname;
        this.createdAt = createdAt;
    }
}
