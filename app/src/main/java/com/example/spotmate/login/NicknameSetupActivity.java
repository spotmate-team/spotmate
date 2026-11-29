package com.example.spotmate.login;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;

import com.example.spotmate.MainActivity;
import com.example.spotmate.R;
import com.example.spotmate.social.NicknameRepository;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FirebaseFirestore;

/**
 * Asks signed-in users that have no nickname yet (Google login, accounts created before nicknames
 * existed) to pick one, so that friend search can find them.
 */
public class NicknameSetupActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private EditText editNickname;
    private Button saveButton;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_nickname_setup);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom);
            return insets;
        });

        auth = FirebaseAuth.getInstance();
        editNickname = findViewById(R.id.edit_nickname);
        saveButton = findViewById(R.id.save_button);

        saveButton.setOnClickListener(v -> save());
        findViewById(R.id.sign_out_link).setOnClickListener(v -> signOut());
    }

    private void save() {
        FirebaseUser user = auth.getCurrentUser();
        if (user == null) {
            signOut();
            return;
        }
        String nickname = editNickname.getText().toString().trim();
        if (nickname.isEmpty()) {
            showMessage(getString(R.string.nickname_setup_empty));
            return;
        }
        if (!NicknameRepository.isValid(nickname)) {
            showMessage(getString(R.string.nickname_setup_invalid));
            return;
        }

        saveButton.setEnabled(false);
        NicknameRepository.reserve(FirebaseFirestore.getInstance(), user.getUid(), nickname)
                .addOnCompleteListener(this, task -> {
                    if (!task.isSuccessful()) {
                        saveButton.setEnabled(true);
                        showMessage(NicknameRepository.isTaken(task.getException())
                                ? getString(R.string.signup_nickname_taken)
                                : getString(R.string.nickname_setup_failed));
                        return;
                    }
                    // Keep the Firebase display name in sync with the chosen nickname.
                    UserProfileChangeRequest request = new UserProfileChangeRequest.Builder()
                            .setDisplayName(nickname)
                            .build();
                    user.updateProfile(request).addOnCompleteListener(this, done -> goToMain());
                });
    }

    private void goToMain() {
        startActivity(new Intent(this, MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    /** Lets people leave without a nickname; the screen shows again at their next login. */
    private void signOut() {
        auth.signOut();
        startActivity(new Intent(this, PWAuthActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
