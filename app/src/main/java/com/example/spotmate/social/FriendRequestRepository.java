package com.example.spotmate.social;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.HashMap;
import java.util.Map;

/**
 * Saving friend requests (#20). Accepting and declining them comes later in the same issue.
 *
 * <p>Structure: {@code friendRequests/{fromUid}_{toUid}} with {@code fromUid}, {@code fromNickname},
 * {@code toUid}, {@code toNickname}, {@code status} and {@code createdAt}. The id is built from
 * the two uids, so one person can never have two requests open to the same person.
 */
public final class FriendRequestRepository {

    public static final String COLLECTION = "friendRequests";
    public static final String STATUS_PENDING = "pending";

    /** Why {@link #send} was refused. Read it from a failed task with {@link #reasonOf}. */
    public static final String REASON_ALREADY_FRIENDS = "already_friends";
    public static final String REASON_ALREADY_REQUESTED = "already_requested";
    public static final String REASON_ALREADY_RECEIVED = "already_received";

    private FriendRequestRepository() {
    }

    public static String requestId(String fromUid, String toUid) {
        return fromUid + "_" + toUid;
    }

    /**
     * Sends a friend request from {@code myUid} to {@code toUid}. Fails with one of the
     * {@code REASON_*} values (see {@link #reasonOf}) if they are already friends, a request is
     * already waiting, or the other person already sent one to me (accept that one instead).
     */
    public static Task<Void> send(FirebaseFirestore db, String myUid, String toUid,
                                  String toNickname) {
        DocumentReference myProfile = db.collection(UserProfile.COLLECTION).document(myUid);
        DocumentReference friendRef = myProfile.collection(Friend.COLLECTION).document(toUid);
        DocumentReference outgoing = db.collection(COLLECTION).document(requestId(myUid, toUid));
        DocumentReference incoming = db.collection(COLLECTION).document(requestId(toUid, myUid));

        return db.runTransaction(tx -> {
            if (tx.get(friendRef).exists()) {
                throw refused(REASON_ALREADY_FRIENDS);
            }
            if (isPending(tx.get(outgoing).getString("status"))) {
                throw refused(REASON_ALREADY_REQUESTED);
            }
            if (isPending(tx.get(incoming).getString("status"))) {
                throw refused(REASON_ALREADY_RECEIVED);
            }
            String myNickname = tx.get(myProfile).getString(UserProfile.FIELD_NICKNAME);
            if (myNickname == null) {
                throw new FirebaseFirestoreException("no nickname",
                        FirebaseFirestoreException.Code.FAILED_PRECONDITION);
            }

            Map<String, Object> request = new HashMap<>();
            request.put("fromUid", myUid);
            request.put("fromNickname", myNickname);
            request.put("toUid", toUid);
            request.put("toNickname", toNickname);
            request.put("status", STATUS_PENDING);
            request.put("createdAt", FieldValue.serverTimestamp());
            tx.set(outgoing, request);
            return null;
        });
    }

    /** The {@code REASON_*} a failed {@link #send} was refused for, or null for any other error. */
    public static String reasonOf(Exception e) {
        if (e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode()
                == FirebaseFirestoreException.Code.ALREADY_EXISTS) {
            return e.getMessage();
        }
        return null;
    }

    private static boolean isPending(String status) {
        return STATUS_PENDING.equals(status);
    }

    private static FirebaseFirestoreException refused(String reason) {
        return new FirebaseFirestoreException(reason,
                FirebaseFirestoreException.Code.ALREADY_EXISTS);
    }
}
