package com.example.spotmate.ui.mypage;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;
import android.widget.EditText;
import android.text.Editable;
import android.text.TextWatcher;
import com.example.spotmate.social.FriendRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.firestore.FirebaseFirestore;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;

import com.example.spotmate.R;

import java.util.ArrayList;
import java.util.List;

public class FriendListFragment extends Fragment {

    @Nullable
    @Override
    public View onCreateView(
            @NonNull LayoutInflater inflater,
            @Nullable ViewGroup container,
            @Nullable Bundle savedInstanceState
    ) {
        View view = inflater.inflate(
                R.layout.fragment_friend_list,
                container,
                false
        );

        // 뒤로가기 버튼
        TextView backButton = view.findViewById(R.id.btn_friend_back);

        backButton.setOnClickListener(v ->
                getParentFragmentManager().popBackStack()
        );

        // 친구 목록 RecyclerView
        RecyclerView recyclerView =
                view.findViewById(R.id.rv_friend_list);

        recyclerView.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        // 닉네임 검색창
        EditText searchInput = view.findViewById(R.id.et_friend_search);

        // 실제 친구 목록
        List<com.example.spotmate.ui.mypage.Friend> friendList = new ArrayList<>();

        FriendAdapter adapter = new FriendAdapter(friendList);
        recyclerView.setAdapter(adapter);

        // 검색어 입력 시 닉네임 필터링
        searchInput.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence s, int start, int count, int after) {}

            @Override
            public void onTextChanged(CharSequence s, int start, int before, int count) {
                adapter.filter(s.toString());
            }

            @Override
            public void afterTextChanged(Editable s) {}
        });

        // 로그인한 사용자 확인
        FirebaseAuth auth = FirebaseAuth.getInstance();
        FirebaseFirestore db = FirebaseFirestore.getInstance();

        if (auth.getCurrentUser() != null) {
            String uid = auth.getCurrentUser().getUid();

            FriendRepository.list(db, uid)
                    .addOnSuccessListener(socialFriends -> {
                        friendList.clear();

                        for (com.example.spotmate.social.Friend friend : socialFriends) {
                            friendList.add(new com.example.spotmate.ui.mypage.Friend(
                                    friend.uid,
                                    friend.uid,
                                    friend.nickname != null ? friend.nickname : "이름 없음",
                                    null
                            ));
                        }

                        adapter.setFriends(friendList);
                    })
                    .addOnFailureListener(e -> {
                        android.util.Log.e(
                                "FriendListFragment",
                                "친구 목록 조회 실패",
                                e
                        );
                    }
                    );
        }

        return view;
    }
}