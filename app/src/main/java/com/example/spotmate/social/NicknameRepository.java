package com.example.spotmate.social;

import com.google.android.gms.tasks.Task;
import com.google.firebase.firestore.DocumentReference;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FieldValue;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.FirebaseFirestoreException;
import com.google.firebase.firestore.SetOptions;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Nickname rules and the Firestore writes shared by sign-up, nickname setup and My Page. */
public final class NicknameRepository {

    public static final String COLLECTION = "nicknames";

    /** The nickname doubles as the friend-search ID, so keep it simple and safe as a Firestore doc id. */
    private static final String VALID_PATTERN = "[\\p{L}\\p{N}_]{2,20}";

    private NicknameRepository() {
    }

    public static boolean isValid(String nickname) {
        return nickname.matches(VALID_PATTERN);
    }

    /** True when {@link #reserve} failed because somebody else already owns the nickname. */
    public static boolean isTaken(Exception e) {
        return e instanceof FirebaseFirestoreException
                && ((FirebaseFirestoreException) e).getCode()
                == FirebaseFirestoreException.Code.ALREADY_EXISTS;
    }

    /**
     * Claims the nickname (unique, case-insensitive) and creates the users/{uid} profile used by
     * friend search. Fails with {@link FirebaseFirestoreException.Code#ALREADY_EXISTS} when taken.
     */
    public static Task<Void> reserve(FirebaseFirestore db, String uid, String nickname) {
        String lower = nickname.toLowerCase(Locale.ROOT);
        DocumentReference nameRef = db.collection(COLLECTION).document(lower);
        DocumentReference userRef = db.collection(UserProfile.COLLECTION).document(uid);

        return db.runTransaction(tx -> {
            if (tx.get(nameRef).exists()) {
                throw new FirebaseFirestoreException("nickname taken",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }
            Map<String, Object> reservation = new HashMap<>();
            reservation.put("uid", uid);
            tx.set(nameRef, reservation);

            Map<String, Object> profile = new HashMap<>();
            profile.put(UserProfile.FIELD_NICKNAME, nickname);
            profile.put(UserProfile.FIELD_NICKNAME_LOWER, lower);
            profile.put("createdAt", FieldValue.serverTimestamp());
            tx.set(userRef, profile, SetOptions.merge());
            return null;
        });
    }

    /**
     * Moves {@code uid} to a new nickname: claims it, frees the old one and updates the profile, all
     * at once. Safe to call with the current nickname. Fails like {@link #reserve} when taken.
     */
    public static Task<Void> change(FirebaseFirestore db, String uid, String nickname) {
        String lower = nickname.toLowerCase(Locale.ROOT);
        DocumentReference nameRef = db.collection(COLLECTION).document(lower);
        DocumentReference userRef = db.collection(UserProfile.COLLECTION).document(uid);

        return db.runTransaction(tx -> {
            DocumentSnapshot name = tx.get(nameRef);
            if (name.exists() && !uid.equals(name.getString("uid"))) {
                throw new FirebaseFirestoreException("nickname taken",
                        FirebaseFirestoreException.Code.ALREADY_EXISTS);
            }
            String oldLower = tx.get(userRef).getString(UserProfile.FIELD_NICKNAME_LOWER);

            Map<String, Object> reservation = new HashMap<>();
            reservation.put("uid", uid);
            tx.set(nameRef, reservation);
            if (oldLower != null && !oldLower.equals(lower)) {
                tx.delete(db.collection(COLLECTION).document(oldLower));
            }

            Map<String, Object> profile = new HashMap<>();
            profile.put(UserProfile.FIELD_NICKNAME, nickname);
            profile.put(UserProfile.FIELD_NICKNAME_LOWER, lower);
            tx.set(userRef, profile, SetOptions.merge());
            return null;
        });
    }
}
