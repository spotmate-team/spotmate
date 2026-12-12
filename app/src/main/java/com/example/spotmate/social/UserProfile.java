package com.example.spotmate.social;

/** A row of the Firestore {@code users} collection: users/{uid}. */
public class UserProfile {

    public static final String COLLECTION = "users";
    public static final String FIELD_NICKNAME = "nickname";
    /** Lower-cased nickname, used for case-insensitive prefix search and as the uniqueness key. */
    public static final String FIELD_NICKNAME_LOWER = "nicknameLower";

    public final String uid;
    public final String nickname;

    public UserProfile(String uid, String nickname) {
        this.uid = uid;
        this.nickname = nickname;
    }
}
