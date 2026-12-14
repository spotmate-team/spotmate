
package com.example.spotmate.ui.mypage;

import android.app.Dialog;
import android.content.Context;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.drawable.ColorDrawable;
import android.net.Uri;
import android.os.Bundle;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.LinearLayout;
import android.util.Log;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.RecyclerView;
import com.example.spotmate.HistoryAdapter;
import com.example.spotmate.VisitHistory;
import com.example.spotmate.social.SocialActivity;
import com.example.spotmate.spotmap.SpotMapActivity;
import java.util.ArrayList;
import java.util.List;
import java.text.SimpleDateFormat;
import java.util.Date;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.firebase.Timestamp;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.firestore.DocumentSnapshot;
import com.google.firebase.firestore.FirebaseFirestore;
import com.google.firebase.auth.UserProfileChangeRequest;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;

import com.example.spotmate.R;
import com.example.spotmate.ui.mypage.FriendListFragment;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.Locale;

public class MyPageFragment extends Fragment {
    private FirebaseFirestore db;

    private FirebaseAuth auth;

    private Uri selectedProfileImageUri = null;

    private ImageView editProfileImageView;


    // 갤러리 이미지 선택
    private final ActivityResultLauncher<String> imagePicker =
            registerForActivityResult(
                    new ActivityResultContracts.GetContent(),
                    uri -> {
                        if (uri != null) {
                            selectedProfileImageUri = uri;

                            if (editProfileImageView != null) {
                                editProfileImageView.setImageURI(uri);
                            }
                        }
                    }
            );

    @Override
    public View onCreateView(
            LayoutInflater inflater,
            ViewGroup container,
            Bundle savedInstanceState
    ) {

        View view = inflater.inflate(
                R.layout.fragment_mypage,
                container,
                false
        );

        db = FirebaseFirestore.getInstance();
        auth = FirebaseAuth.getInstance();

        // 저장된 프로필 정보 불러오기
        Context context = requireContext();

        android.content.SharedPreferences prefs =
                context.getSharedPreferences(
                        "spotmate_profile",
                        Context.MODE_PRIVATE
                );

        String savedNickname = prefs.getString("nickname", null);
        String savedIntroduction = prefs.getString("introduction", null);

        if (savedNickname != null) {
            ((TextView) view.findViewById(R.id.tv_nickname))
                    .setText(savedNickname);
        }

        // Firebase 로그인 사용자 정보 가져오기
        if (auth.getCurrentUser() != null) {
            FirebaseUser user = auth.getCurrentUser();
            String uid = user.getUid();

            String firebaseNickname = user.getDisplayName();

            if (firebaseNickname != null && !firebaseNickname.isEmpty()) {
                ((TextView)view.findViewById(R.id.tv_nickname))
                        .setText(firebaseNickname);
            }

            // 게시글 수와 친구 수 조회
            TextView tvPostCount = view.findViewById(R.id.tv_post_count);
            TextView tvFriendCount = view.findViewById(R.id.tv_friend_count);

            loadPostCount(uid, tvPostCount);
            loadFriendCount(uid, tvFriendCount);
        }

        TextView introductionView =
                view.findViewById(R.id.tv_introduction);

        if (savedIntroduction != null) {
            introductionView.setText(savedIntroduction);
        }

// Firebase 로그인 사용자의 자기소개 불러오기
        if (auth.getCurrentUser() != null) {
            String uid = auth.getCurrentUser().getUid();
            loadIntroduction(uid, introductionView);
        }

        // 저장된 프로필 사진 불러오기
        String savedImagePath =
                prefs.getString("profile_image_path", null);

        if (savedImagePath != null) {
            File imageFile = new File(savedImagePath);

            if (imageFile.exists()) {
                ((ImageView) view.findViewById(R.id.iv_profile))
                        .setImageURI(Uri.fromFile(imageFile));
            }
        }

        // 방문 기록 RecyclerView 연결
        RecyclerView rvVisitHistory =
                view.findViewById(R.id.rv_visit_history);
        TextView tvEmptyHistory = view.findViewById(R.id.tv_empty_history);

// 방문 기록 목록 생성
        List<VisitHistory> historyList = new ArrayList<>();

        rvVisitHistory.setLayoutManager(
                new LinearLayoutManager(requireContext())
        );

        HistoryAdapter historyAdapter = new HistoryAdapter(historyList);
        rvVisitHistory.setAdapter(historyAdapter);

// 현재 로그인한 사용자 확인
        if (auth.getCurrentUser() != null) {
            String uid = auth.getCurrentUser().getUid();

            db.collection("spots")
                    .whereEqualTo("authorUid", uid)
                    .get()
                    .addOnSuccessListener(querySnapshot -> {
                        historyList.clear();

                        // 조회된 장소들을 방문 기록으로 변환
                        for (DocumentSnapshot document : querySnapshot.getDocuments()) {
                            String placeName = document.getString("placeName");
                            String review = document.getString("comment");
                            // 스팟 저장 시 createdAt은 숫자(밀리초)로 저장되므로 Timestamp와 숫자 둘 다 처리
                            Object createdAtValue = document.get("createdAt");
                            Long createdAtMillisOrNull = null;
                            if (createdAtValue instanceof Timestamp) {
                                createdAtMillisOrNull = ((Timestamp) createdAtValue).toDate().getTime();
                            } else if (createdAtValue instanceof Number) {
                                createdAtMillisOrNull = ((Number) createdAtValue).longValue();
                            }

                            // 실제 장소 정보가 없는 문서는 방문 기록에서 제외
                            if (createdAtMillisOrNull == null || placeName == null || placeName.trim().isEmpty()) {
                                continue;
                            }

                            long createdAtMillis = createdAtMillisOrNull;
                            long expiresAtMillis = createdAtMillis + (6 * 60 * 60 * 1000L);

                            String date = new SimpleDateFormat(
                                    "MM.dd", Locale.KOREAN
                            ).format(new Date(createdAtMillis));

                            String remainingTime = "";

                            long remainingMillis = expiresAtMillis - System.currentTimeMillis();

                            if (remainingMillis > 0) {
                                long remainingMinutes = (remainingMillis + 59999) / 60000;
                                long hours = remainingMinutes / 60;
                                long minutes = remainingMinutes % 60;

                                remainingTime = hours > 0
                                        ? "지도에 " + hours + "시간 " + minutes + "분 남음"
                                        : "지도에 " + minutes + "분 남음";
                            }

                            historyList.add(new VisitHistory(
                                    placeName != null ? placeName : "이름 없는 장소",
                                    date,
                                    review != null ? review : "",
                                    remainingTime
                            ));
                        }

                        if (historyList.isEmpty()) {
                            tvEmptyHistory.setVisibility(View.VISIBLE);
                            rvVisitHistory.setVisibility(View.GONE);
                        } else {
                            tvEmptyHistory.setVisibility(View.GONE);
                            rvVisitHistory.setVisibility(View.VISIBLE);
                        }

                        // 최신 등록 장소가 위로 오도록 정렬
                        historyList.sort((a, b) -> 0); // 다음 단계에서 정렬 방식 보완
                        historyAdapter.notifyDataSetChanged();
                    })
                    .addOnFailureListener(e ->
                            Log.e("MyPageFragment", "방문 기록 조회 실패", e)
                    );
        }

        // 친구 수 클릭 시 친구 목록으로 이동
        View layoutFriendCount = view.findViewById(R.id.layout_friend_count);

        layoutFriendCount.setOnClickListener(v -> {
            requireActivity().getSupportFragmentManager()
                    .beginTransaction()
                    .replace(R.id.fragment_container, new FriendListFragment())
                    .addToBackStack(null)
                    .commit();
        });

        // 프로필 수정 버튼
        View editButton = view.findViewById(R.id.btn_edit_profile);

        editButton.setOnClickListener(v -> showEditProfileDialog(view));

        // 뒤로가기 버튼: 소셜 화면으로 이동
        view.findViewById(R.id.btn_back).setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), SocialActivity.class));
            requireActivity().finish();
        });

        // 로그아웃: 확인 후 Firebase·구글 로그인 상태를 지우고 로그인 화면으로 이동
        view.findViewById(R.id.btn_logout).setOnClickListener(v ->
                new androidx.appcompat.app.AlertDialog.Builder(requireContext())
                        .setMessage("로그아웃할까요?")
                        .setNegativeButton("취소", null)
                        .setPositiveButton("로그아웃", (d, which) -> logout())
                        .show());

// 하단 소셜 탭
        view.findViewById(R.id.tab_social).setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), SocialActivity.class));
            requireActivity().finish();
        });

// 하단 홈 탭
        view.findViewById(R.id.tab_home).setOnClickListener(v -> {
            startActivity(new Intent(requireContext(), SpotMapActivity.class));
            requireActivity().finish();
        });

// 하단 추가 탭
        view.findViewById(R.id.tab_add).setOnClickListener(v -> {
            Intent intent = new Intent(requireContext(), SpotMapActivity.class);
            intent.putExtra("openAddPanel", true);
            startActivity(intent);
            requireActivity().finish();
        });

        return view;
    }

    // 프로필 수정 팝업 표시
    private void showEditProfileDialog(View mainView) {

        Dialog dialog = new Dialog(requireContext());

        selectedProfileImageUri = null;

        View dialogView = getLayoutInflater().inflate(
                R.layout.edit_profile,
                null
        );

        dialog.setContentView(dialogView);

        // 팝업 프로필 이미지 연결
        editProfileImageView =
                dialogView.findViewById(R.id.edit_profile_image);

        // 이전에 저장한 프로필 사진 불러오기
        android.content.SharedPreferences prefs =
                requireContext().getSharedPreferences(
                        "spotmate_profile",
                        Context.MODE_PRIVATE
                );

        String savedImagePath =
                prefs.getString("profile_image_path", null);

        if (savedImagePath != null) {
            File imageFile = new File(savedImagePath);

            if (imageFile.exists()) {
                editProfileImageView.setImageURI(Uri.fromFile(imageFile));
            }
        }

        // 사진 변경 버튼
        View changePhotoButton =
                dialogView.findViewById(R.id.btn_change_photo);

        changePhotoButton.setOnClickListener(v ->
                imagePicker.launch("image/*")
        );

        // 기존 닉네임과 자기소개 가져오기
        String currentNickname =
                ((TextView) mainView.findViewById(R.id.tv_nickname))
                        .getText().toString();

        String currentIntroduction =
                ((TextView) mainView.findViewById(R.id.tv_introduction))
                        .getText().toString();

        EditText nicknameInput =
                dialogView.findViewById(R.id.edit_nickname);

        EditText introductionInput =
                dialogView.findViewById(R.id.edit_introduction);

        nicknameInput.setText(currentNickname);
        introductionInput.setText(currentIntroduction);

        // 팝업 배경 투명하게 설정
        dialog.getWindow().setBackgroundDrawable(
                new ColorDrawable(Color.TRANSPARENT)
        );

        dialog.show();

        // 팝업 크기 및 위치
        dialog.getWindow().setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT
        );

        dialog.getWindow().setGravity(Gravity.BOTTOM);

        // 취소 버튼
        View cancelButton =
                dialogView.findViewById(R.id.btn_cancel_edit);

        cancelButton.setOnClickListener(v -> dialog.dismiss());

        // 저장 버튼
        View saveButton =
                dialogView.findViewById(R.id.btn_save_edit);

        saveButton.setOnClickListener(v -> {

            // 수정한 닉네임과 자기소개 가져오기
            String newNickname = nicknameInput.getText().toString();

            String newIntroduction =
                    introductionInput.getText().toString();

            // 마이페이지 화면에 반영
            ((TextView) mainView.findViewById(R.id.tv_nickname))
                    .setText(newNickname);

            ((TextView) mainView.findViewById(R.id.tv_introduction))
                    .setText(newIntroduction);

            // 닉네임과 자기소개 저장
            android.content.SharedPreferences savePrefs =
                    requireContext().getSharedPreferences(
                            "spotmate_profile",
                            Context.MODE_PRIVATE
                    );

            savePrefs.edit()
                    .putString("nickname", newNickname)
                    .putString("introduction", newIntroduction)
                    .apply();

            // Firebase 로그인 사용자 확인 후 자기소개 서버 저장
            if (auth.getCurrentUser() != null) {
                FirebaseUser user = auth.getCurrentUser();

                // 자기소개 Firestore 저장
                saveIntroduction(user.getUid(), newIntroduction);

                // Firebase 닉네임 갱신
                UserProfileChangeRequest profileUpdates =
                        new UserProfileChangeRequest.Builder()
                                .setDisplayName(newNickname)
                                .build();

                user.updateProfile(profileUpdates)
                        .addOnSuccessListener(unused -> {
                            // 닉네임 갱신 성공
                        })
                        .addOnFailureListener(e -> {
                            e.printStackTrace();
                        });
            }

            // 선택한 사진이 있다면 내부 저장소에 복사
            if (selectedProfileImageUri != null) {

                File imageFile = new File(
                        requireContext().getFilesDir(),
                        "profile_image.jpg"
                );

                try (
                        InputStream inputStream =
                                requireContext().getContentResolver()
                                        .openInputStream(selectedProfileImageUri);

                        FileOutputStream outputStream =
                                new FileOutputStream(imageFile)
                ) {

                    if (inputStream != null) {
                        byte[] buffer = new byte[8192];
                        int length;

                        while ((length = inputStream.read(buffer)) != -1) {
                            outputStream.write(buffer, 0, length);
                        }
                    }

                } catch (IOException e) {
                    e.printStackTrace();
                }

                // 사진 경로 저장
                if (imageFile.exists() && imageFile.length() > 0) {

                    savePrefs.edit()
                            .putString(
                                    "profile_image_path",
                                    imageFile.getAbsolutePath()
                            )
                            .apply();

                    ((ImageView) mainView.findViewById(R.id.iv_profile))
                            .setImageURI(Uri.fromFile(imageFile));
                }
            }

            // 팝업 닫기
            dialog.dismiss();
        });
    }
    // 자기소개를 Firestore에 저장
    private void saveIntroduction(String uid, String introduction) {
        db.collection("users")
                .document(uid)
                .set(
                        java.util.Collections.singletonMap(
                                "introduction",
                                introduction
                        ),
                        com.google.firebase.firestore.SetOptions.merge()
                )
                .addOnSuccessListener(unused -> {
                    // 저장 성공
                })
                .addOnFailureListener(e -> {
                    e.printStackTrace();
                });
    }

    // Firestore에서 자기소개 불러오기
    private void loadIntroduction(String uid, TextView introductionView) {

        db.collection("users")
                .document(uid)
                .get()
                .addOnSuccessListener(documentSnapshot -> {

                    if (documentSnapshot.exists()) {

                        String introduction =
                                documentSnapshot.getString("introduction");

                        if (introduction != null) {
                            introductionView.setText(introduction);
                        }
                    }
                })
                .addOnFailureListener(e -> {
                    e.printStackTrace();
                });
    }

    // 로그아웃: 구글 계정 선택 상태까지 지워야 다음 로그인 때 계정을 다시 고를 수 있음
    private void logout() {
        Context context = requireContext().getApplicationContext();
        FirebaseAuth.getInstance().signOut();

        androidx.credentials.CredentialManager.create(context).clearCredentialStateAsync(
                new androidx.credentials.ClearCredentialStateRequest(),
                null,
                androidx.core.content.ContextCompat.getMainExecutor(context),
                new androidx.credentials.CredentialManagerCallback<Void,
                        androidx.credentials.exceptions.ClearCredentialException>() {
                    @Override
                    public void onResult(Void result) { }

                    @Override
                    public void onError(
                            @androidx.annotation.NonNull
                            androidx.credentials.exceptions.ClearCredentialException e) {
                        Log.w("MyPageFragment", "구글 로그인 상태 초기화 실패", e);
                    }
                });

        Intent intent = new Intent(context, com.example.spotmate.login.PWAuthActivity.class);
        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK);
        startActivity(intent);
    }

    // 게시글 수 조회
    private void loadPostCount(String uid, TextView postCountView) {
        db.collection("spots")
                .whereEqualTo("authorUid", uid)
                .get()
                .addOnSuccessListener(querySnapshot ->
                        postCountView.setText(
                                String.valueOf(querySnapshot.size())
                        )
                )
                .addOnFailureListener(e ->
                        Log.e("MyPageFragment", "게시글 수 조회 실패", e)
                );
    }

    // 친구 수 조회
    private void loadFriendCount(String uid, TextView friendCountView) {
        db.collection("users")
                .document(uid)
                .collection("friends")
                .get()
                .addOnSuccessListener(querySnapshot ->
                        friendCountView.setText(
                                String.valueOf(querySnapshot.size())
                        )
                )
                .addOnFailureListener(e ->
                        Log.e("MyPageFragment", "친구 수 조회 실패", e)
                );
    }
}
