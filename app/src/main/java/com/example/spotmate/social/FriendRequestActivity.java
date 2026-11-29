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

import java.util.ArrayList;
import java.util.List;

/** Friend requests: the ones I received (accept / decline) and the ones I sent (pending). */
public class FriendRequestActivity extends AppCompatActivity {

    private FriendRequestAdapter receivedAdapter;
    private FriendRequestAdapter sentAdapter;
    private RecyclerView receivedList;
    private RecyclerView sentList;
    private View receivedEmpty;
    private View sentEmpty;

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

        receivedList = findViewById(R.id.received_list);
        sentList = findViewById(R.id.sent_list);
        receivedEmpty = findViewById(R.id.received_empty);
        sentEmpty = findViewById(R.id.sent_empty);

        // Accept / decline are saved by the friend request data work (server issue #20).
        FriendRequestAdapter.OnRequestActionListener soon = new FriendRequestAdapter.OnRequestActionListener() {
            @Override
            public void onAccept(FriendRequest request) {
                Toast.makeText(FriendRequestActivity.this,
                        R.string.friend_request_action_soon, Toast.LENGTH_SHORT).show();
            }

            @Override
            public void onDecline(FriendRequest request) {
                Toast.makeText(FriendRequestActivity.this,
                        R.string.friend_request_action_soon, Toast.LENGTH_SHORT).show();
            }
        };
        receivedAdapter = new FriendRequestAdapter(soon);
        sentAdapter = new FriendRequestAdapter(soon);
        receivedList.setLayoutManager(new LinearLayoutManager(this));
        receivedList.setAdapter(receivedAdapter);
        sentList.setLayoutManager(new LinearLayoutManager(this));
        sentList.setAdapter(sentAdapter);

        findViewById(R.id.back_button).setOnClickListener(v -> finish());

        showRequests(loadReceived(), loadSent());
    }

    // TODO(#20): replace the sample rows below with the Firestore friend request data.
    private List<FriendRequest> loadReceived() {
        List<FriendRequest> list = new ArrayList<>();
        list.add(new FriendRequest("sample-wonhui", "wonhui", FriendRequest.Direction.RECEIVED));
        return list;
    }

    private List<FriendRequest> loadSent() {
        List<FriendRequest> list = new ArrayList<>();
        list.add(new FriendRequest("sample-neon", "neon", FriendRequest.Direction.SENT));
        return list;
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
