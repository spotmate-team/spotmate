package com.example.spotmate.ui.mypage;

import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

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

        // 테스트용 친구 데이터
        List<Friend> friendList = new ArrayList<>();

        friendList.add(new Friend("test1", "ab_8", "친구1", null));
        friendList.add(new Friend("test2", "abc0", "친구2", null));
        friendList.add(new Friend("test3", "abcd", "친구3", null));
        friendList.add(new Friend("test4", "abcd123", "친구4", null));

        FriendAdapter adapter = new FriendAdapter(friendList);
        recyclerView.setAdapter(adapter);

        return view;
    }
}