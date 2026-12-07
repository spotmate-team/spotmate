package com.example.spotmate.social;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.CollectionReference;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.Query;
import com.google.firebase.firestore.QueryDocumentSnapshot;
import com.google.firebase.firestore.Transaction;
import com.google.firebase.firestore.WriteBatch;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Friend relationship data (#19).
 *
 * <p>Structure: {@code users/{uid}/friends/{friendUid}} with {@code nickname} and
 * {@code createdAt}. A friendship exists on both sides, and both copies are written or deleted in
 * one batch so they never disagree.
 *
 * <p>Accepting a friend request (#20) uses {@link #add}. Access control by friendship (#21) uses
 * {@link #isFriend}.
 */
public final class FriendRepository {

    private FriendRepository() {
    }

    private static CollectionReference friendsOf(FirebaseFirestore db, String uid) {
        return db.collection(UserProfile.COLLECTION).document(uid).collection(Friend.COLLECTION);
    }

    /** Creates the friendship on both sides. Safe to call again: it just rewrites the same data. */
    public static Task<Void> add(FirebaseFirestore db, String myUid, String myNickname,
                                 String friendUid, String friendNickname) {
        WriteBatch batch = db.batch();
        batch.set(friendsOf(db, myUid).document(friendUid), data(friendNickname));
        batch.set(friendsOf(db, friendUid).document(myUid), data(myNickname));
        return batch.commit();
    }

    /** Same as {@link #add}, as part of a transaction that also has other work to do. */
    static void add(Transaction tx, FirebaseFirestore db, String myUid, String myNickname,
                    String friendUid, String friendNickname) {
        tx.set(friendsOf(db, myUid).document(friendUid), data(friendNickname));
        tx.set(friendsOf(db, friendUid).document(myUid), data(myNickname));
    }

    /** Ends the friendship on both sides. Does nothing if they were not friends. */
    public static Task<Void> remove(FirebaseFirestore db, String myUid, String friendUid) {
        WriteBatch batch = db.batch();
        batch.delete(friendsOf(db, myUid).document(friendUid));
        batch.delete(friendsOf(db, friendUid).document(myUid));
        return batch.commit();
    }

    /** Whether {@code otherUid} is in {@code myUid}'s friend list. */
    public static Task<Boolean> isFriend(FirebaseFirestore db, String myUid, String otherUid) {
        DocumentReference ref = friendsOf(db, myUid).document(otherUid);
        return ref.get().continueWith(task -> task.getResult().exists());
    }

    /** The friends of {@code uid}, oldest friendship first. */
    public static Task<List<Friend>> list(FirebaseFirestore db, String uid) {
        return friendsOf(db, uid)
                .orderBy(Friend.FIELD_CREATED_AT, Query.Direction.ASCENDING)
                .get()
                .continueWith(task -> {
                    List<Friend> friends = new ArrayList<>();
                    for (QueryDocumentSnapshot doc : task.getResult()) {
                        friends.add(toFriend(doc));
                    }
                    return friends;
                });
    }

    private static Friend toFriend(DocumentSnapshot doc) {
        Timestamp createdAt = doc.getTimestamp(Friend.FIELD_CREATED_AT);
        return new Friend(doc.getId(), doc.getString(Friend.FIELD_NICKNAME), createdAt);
    }

    private static Map<String, Object> data(String nickname) {
        Map<String, Object> data = new HashMap<>();
        data.put(Friend.FIELD_NICKNAME, nickname);
        data.put(Friend.FIELD_CREATED_AT, FieldValue.serverTimestamp());
        return data;
    }
}
