package com.example.spotmate.social;

import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;
import android.widget.EditText;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.spotmate.R;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.firestore.QuerySnapshot;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/** Friend ID (nickname) search: type a nickname prefix and get matching users. */
public class FriendSearchActivity extends AppCompatActivity {

    private static final long DEBOUNCE_MS = 300;
    private static final int MAX_RESULTS = 20;

    private final Handler handler = new Handler(Looper.getMainLooper());
    private FirebaseFirestore db;
    private String myUid;

    private EditText editSearch;
    private RecyclerView resultList;
    private TextView statusText;
    private FriendSearchAdapter adapter;

    /** Query the latest results belong to; older responses are dropped. */
    private String activeQuery = "";
    private Runnable pendingSearch;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_friend_search);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        myUid = me != null ? me.getUid() : null;

        editSearch = findViewById(R.id.edit_search);
        resultList = findViewById(R.id.result_list);
        statusText = findViewById(R.id.status_text);

        adapter = new FriendSearchAdapter(this::sendFriendRequest);
        resultList.setLayoutManager(new LinearLayoutManager(this));
        resultList.setAdapter(adapter);

        findViewById(R.id.back_button).setOnClickListener(v -> finish());
        findViewById(R.id.mail_button).setOnClickListener(v ->
                startActivity(new Intent(this, FriendRequestActivity.class)));

        editSearch.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
            }

            @Override
            public void afterTextChanged(Editable s) {
                scheduleSearch(s.toString());
            }
        });
    }

    @Override
    protected void onStart() {
        super.onStart();
        updateMailDot();
    }

    /** The dot on the mail icon shows only while a received request is waiting for an answer. */
    private void updateMailDot() {
        if (myUid == null) {
            return;
        }
        FriendRequestRepository.listReceived(db, myUid)
                .addOnSuccessListener(this, requests -> findViewById(R.id.mail_dot)
                        .setVisibility(requests.isEmpty() ? View.GONE : View.VISIBLE));
    }

    @Override
    protected void onDestroy() {
        handler.removeCallbacksAndMessages(null);
        super.onDestroy();
    }

    private void sendFriendRequest(UserProfile user) {
        if (myUid == null) {
            return;
        }
        FriendRequestRepository.send(db, myUid, user.uid, user.nickname)
                .addOnSuccessListener(unused ->
                        Toast.makeText(this, R.string.friend_search_add_done, Toast.LENGTH_SHORT).show())
                .addOnFailureListener(e -> {
                    String reason = FriendRequestRepository.reasonOf(e);
                    int message = R.string.friend_search_add_failed;
                    if (FriendRequestRepository.REASON_ALREADY_FRIENDS.equals(reason)) {
                        message = R.string.friend_search_add_already_friends;
                    } else if (FriendRequestRepository.REASON_ALREADY_REQUESTED.equals(reason)) {
                        message = R.string.friend_search_add_already_requested;
                    } else if (FriendRequestRepository.REASON_ALREADY_RECEIVED.equals(reason)) {
                        message = R.string.friend_search_add_already_received;
                    }
                    Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
                });
    }

    private void scheduleSearch(String raw) {
        if (pendingSearch != null) {
            handler.removeCallbacks(pendingSearch);
        }
        String query = raw.trim().toLowerCase(Locale.ROOT);
        activeQuery = query;
        if (query.isEmpty()) {
            showStatus(getString(R.string.friend_search_prompt));
            return;
        }
        pendingSearch = () -> search(query);
        handler.postDelayed(pendingSearch, DEBOUNCE_MS);
    }

    private void search(String query) {
        // Prefix match on the lower-cased nickname: [query, query + U+F8FF]
        db.collection(UserProfile.COLLECTION)
                .orderBy(UserProfile.FIELD_NICKNAME_LOWER)
                .startAt(query)
                .endAt(query + "")
                .limit(MAX_RESULTS + 1)
                .get()
                .addOnSuccessListener(snapshot -> {
                    if (!query.equals(activeQuery)) {
                        return; // the user kept typing; a newer search owns the screen
                    }
                    showResults(snapshot);
                })
                .addOnFailureListener(e -> {
                    if (!query.equals(activeQuery)) {
                        return;
                    }
                    showStatus(getString(R.string.friend_search_failed));
                });
    }

    private void showResults(QuerySnapshot snapshot) {
        List<UserProfile> users = new ArrayList<>();
        for (DocumentSnapshot doc : snapshot.getDocuments()) {
            if (doc.getId().equals(myUid)) {
                continue; // can't add yourself
            }
            String nickname = doc.getString(UserProfile.FIELD_NICKNAME);
            if (nickname != null) {
                users.add(new UserProfile(doc.getId(), nickname));
            }
            if (users.size() == MAX_RESULTS) {
                break;
            }
        }
        if (users.isEmpty()) {
            showStatus(getString(R.string.friend_search_empty));
            return;
        }
        adapter.setItems(users);
        resultList.setVisibility(View.VISIBLE);
        statusText.setVisibility(View.GONE);
    }

    private void showStatus(String message) {
        adapter.setItems(new ArrayList<>());
        resultList.setVisibility(View.GONE);
        statusText.setText(message);
        statusText.setVisibility(View.VISIBLE);
    }
}
