
package com.example.spotmate.ui.mypage;

import android.app.Dialog;
import android.content.Context;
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

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.fragment.app.Fragment;

import com.example.spotmate.R;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;

public class MyPageFragment extends Fragment {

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

        if (savedIntroduction != null) {
            ((TextView) view.findViewById(R.id.tv_introduction))
                    .setText(savedIntroduction);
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

        // 프로필 수정 버튼
        View editButton = view.findViewById(R.id.btn_edit_profile);

        editButton.setOnClickListener(v -> showEditProfileDialog(view));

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
                imagePicker.launch("image/")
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
}
