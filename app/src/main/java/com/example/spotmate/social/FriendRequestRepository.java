package com.example.spotmate.social;

import com.google.android.gms.tasks.Task;
import com.google.firebase.Timestamp;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Friend request data (#20): send, list, accept and decline.
 *
 * <p>Structure: {@code friendRequests/{fromUid}_{toUid}} with {@code fromUid}, {@code fromNickname},
 * {@code toUid}, {@code toNickname}, {@code status} and {@code createdAt}. The id is built from
 * the two uids, so one person can never have two requests open to the same person.
 */
public final class FriendRequestRepository {

    public static final String COLLECTION = "friendRequests";
    public static final String STATUS_PENDING = "pending";
    public static final String STATUS_ACCEPTED = "accepted";
    public static final String STATUS_DECLINED = "declined";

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

    /** Requests waiting for my answer, oldest first. */
    public static Task<List<FriendRequest>> listReceived(FirebaseFirestore db, String myUid) {
        return listPending(db, myUid, FriendRequest.Direction.RECEIVED);
    }

    /** Requests I sent that are still waiting, oldest first. */
    public static Task<List<FriendRequest>> listSent(FirebaseFirestore db, String myUid) {
        return listPending(db, myUid, FriendRequest.Direction.SENT);
    }

    /**
     * Accepts the request {@code fromUid} sent me: creates the friendship on both sides and marks
     * the request accepted, all at once. Fails if the request is no longer pending.
     */
    public static Task<Void> accept(FirebaseFirestore db, String myUid, String fromUid) {
        DocumentReference ref = db.collection(COLLECTION).document(requestId(fromUid, myUid));
        DocumentReference myProfile = db.collection(UserProfile.COLLECTION).document(myUid);
        DocumentReference fromProfile = db.collection(UserProfile.COLLECTION).document(fromUid);
        return db.runTransaction(tx -> {
            requirePending(tx.get(ref));
            // Read the profiles: a nickname may have changed since the request was sent.
            FriendRepository.add(tx, db,
                    myUid, tx.get(myProfile).getString(UserProfile.FIELD_NICKNAME),
                    fromUid, tx.get(fromProfile).getString(UserProfile.FIELD_NICKNAME));
            tx.update(ref, "status", STATUS_ACCEPTED);
            return null;
        });
    }

    /** Declines the request {@code fromUid} sent me. They may send a new one later. */
    public static Task<Void> decline(FirebaseFirestore db, String myUid, String fromUid) {
        DocumentReference ref = db.collection(COLLECTION).document(requestId(fromUid, myUid));
        return db.runTransaction(tx -> {
            requirePending(tx.get(ref));
            tx.update(ref, "status", STATUS_DECLINED);
            return null;
        });
    }

    private static Task<List<FriendRequest>> listPending(FirebaseFirestore db, String myUid,
                                                         FriendRequest.Direction direction) {
        boolean received = direction == FriendRequest.Direction.RECEIVED;
        // Two equality filters need no composite index; ordering in the query would, so sort here.
        return db.collection(COLLECTION)
                .whereEqualTo(received ? "toUid" : "fromUid", myUid)
                .whereEqualTo("status", STATUS_PENDING)
                .get()
                .continueWith(task -> {
                    List<DocumentSnapshot> docs = new ArrayList<>(task.getResult().getDocuments());
                    docs.sort((a, b) -> createdAt(a).compareTo(createdAt(b)));
                    List<FriendRequest> requests = new ArrayList<>();
                    for (DocumentSnapshot doc : docs) {
                        requests.add(new FriendRequest(
                                doc.getString(received ? "fromUid" : "toUid"),
                                doc.getString(received ? "fromNickname" : "toNickname"),
                                direction));
                    }
                    return requests;
                });
    }

    private static Timestamp createdAt(DocumentSnapshot doc) {
        // Estimate a server time that has not arrived yet, so the sort never sees null.
        return doc.getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE);
    }

    private static void requirePending(DocumentSnapshot request)
            throws FirebaseFirestoreException {
        if (!isPending(request.getString("status"))) {
            throw new FirebaseFirestoreException("request is not pending",
                    FirebaseFirestoreException.Code.FAILED_PRECONDITION);
        }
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
