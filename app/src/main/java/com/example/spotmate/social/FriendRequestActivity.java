package com.example.spotmate.social;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.spotmate.R;
import com.google.android.gms.tasks.Task;
import com.google.android.gms.tasks.Tasks;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.FirebaseFirestore;

import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Friend requests: the ones I received (accept / decline) and the ones I sent (pending). */
public class FriendRequestActivity extends AppCompatActivity {

    private FriendRequestAdapter receivedAdapter;
    private FriendRequestAdapter sentAdapter;
    private RecyclerView receivedList;
    private RecyclerView sentList;
    private View receivedEmpty;
    private View sentEmpty;

    private FirebaseFirestore db;
    private String myUid;
    /** Uids whose request is being accepted or declined right now. */
    private final Set<String> answering = new HashSet<>();

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_friend_request);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        db = FirebaseFirestore.getInstance();
        FirebaseUser me = FirebaseAuth.getInstance().getCurrentUser();
        myUid = me != null ? me.getUid() : null;

        receivedList = findViewById(R.id.received_list);
        sentList = findViewById(R.id.sent_list);
        receivedEmpty = findViewById(R.id.received_empty);
        sentEmpty = findViewById(R.id.sent_empty);

        FriendRequestAdapter.OnRequestActionListener listener = new FriendRequestAdapter.OnRequestActionListener() {
            @Override
            public void onAccept(FriendRequest request) {
                answer(request, true);
            }

            @Override
            public void onDecline(FriendRequest request) {
                answer(request, false);
            }
        };
        receivedAdapter = new FriendRequestAdapter(listener);
        sentAdapter = new FriendRequestAdapter(listener);
        receivedList.setLayoutManager(new LinearLayoutManager(this));
        receivedList.setAdapter(receivedAdapter);
        sentList.setLayoutManager(new LinearLayoutManager(this));
        sentList.setAdapter(sentAdapter);

        findViewById(R.id.back_button).setOnClickListener(v -> finish());
    }

    @Override
    protected void onStart() {
        super.onStart();
        loadRequests();
    }

    private void loadRequests() {
        if (myUid == null) {
            return;
        }
        Task<List<FriendRequest>> received = FriendRequestRepository.listReceived(db, myUid);
        Task<List<FriendRequest>> sent = FriendRequestRepository.listSent(db, myUid);
        Tasks.whenAll(received, sent)
                .addOnSuccessListener(this, unused ->
                        showRequests(received.getResult(), sent.getResult()))
                .addOnFailureListener(this, e -> Toast.makeText(this,
                        R.string.friend_request_load_failed, Toast.LENGTH_SHORT).show());
    }

    private void answer(FriendRequest request, boolean accept) {
        if (myUid == null || !answering.add(request.uid)) {
            return; // the first tap on this request is still being saved
        }
        Task<Void> task = accept
                ? FriendRequestRepository.accept(db, myUid, request.uid)
                : FriendRequestRepository.decline(db, myUid, request.uid);
        task.addOnCompleteListener(this, done -> {
            answering.remove(request.uid);
            int message = R.string.friend_request_action_failed;
            if (done.isSuccessful()) {
                message = accept ? R.string.friend_request_accepted : R.string.friend_request_declined;
            }
            Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
            loadRequests();
        });
    }

    private void showRequests(List<FriendRequest> received, List<FriendRequest> sent) {
        receivedAdapter.setItems(received);
        sentAdapter.setItems(sent);
        receivedList.setVisibility(received.isEmpty() ? View.GONE : View.VISIBLE);
        receivedEmpty.setVisibility(received.isEmpty() ? View.VISIBLE : View.GONE);
        sentList.setVisibility(sent.isEmpty() ? View.GONE : View.VISIBLE);
        sentEmpty.setVisibility(sent.isEmpty() ? View.VISIBLE : View.GONE);
    }
}
