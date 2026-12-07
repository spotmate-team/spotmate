package com.example.spotmate.login;

import android.content.Intent;
import android.os.Bundle;
import android.os.CancellationSignal;
import android.util.Patterns;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.Insets;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.credentials.Credential;
import androidx.credentials.CredentialManager;
import androidx.credentials.CredentialManagerCallback;
import androidx.credentials.CustomCredential;
import androidx.credentials.GetCredentialRequest;
import androidx.credentials.GetCredentialResponse;
import androidx.credentials.exceptions.GetCredentialCancellationException;
import androidx.credentials.exceptions.GetCredentialException;
import androidx.credentials.exceptions.NoCredentialException;

import com.example.spotmate.MainActivity;
import com.example.spotmate.R;
import com.google.android.libraries.identity.googleid.GetGoogleIdOption;
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential;
import com.google.firebase.FirebaseNetworkException;
import com.google.firebase.FirebaseTooManyRequestsException;
import com.google.firebase.auth.FirebaseAuth;
import com.google.firebase.auth.FirebaseAuthInvalidCredentialsException;
import com.google.firebase.auth.FirebaseAuthInvalidUserException;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.GoogleAuthProvider;

public class PWAuthActivity extends AppCompatActivity {

    private FirebaseAuth auth;
    private EditText editEmail;
    private EditText editPassword;
    private Button loginButton;
    private View googleButton;
    private CredentialManager credentialManager;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        WindowCompat.enableEdgeToEdge(getWindow());
        setContentView(R.layout.activity_pwauth);

        View header = findViewById(R.id.header);
        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main), (v, insets) -> {
            Insets systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars());
            // The olive header extends behind the status bar; only pad its content down.
            header.setPadding(0, systemBars.top, 0, 0);
            v.setPadding(systemBars.left, 0, systemBars.right, systemBars.bottom);
            return insets;
        });

        findViewById(R.id.signup_text).setOnClickListener(v ->
                startActivity(new Intent(this, SignUpActivity.class)));

        auth = FirebaseAuth.getInstance();
        editEmail = findViewById(R.id.edit_email);
        editPassword = findViewById(R.id.edit_password);
        loginButton = findViewById(R.id.login_button);
        loginButton.setOnClickListener(v -> signIn());

        credentialManager = CredentialManager.create(this);
        googleButton = findViewById(R.id.google_button);
        googleButton.setOnClickListener(v -> signInWithGoogle());
    }

    private void signInWithGoogle() {
        GetGoogleIdOption googleIdOption = new GetGoogleIdOption.Builder()
                .setFilterByAuthorizedAccounts(false)
                .setServerClientId(getString(R.string.google_web_client_id))
                .build();
        GetCredentialRequest request = new GetCredentialRequest.Builder()
                .addCredentialOption(googleIdOption)
                .build();

        googleButton.setEnabled(false);
        credentialManager.getCredentialAsync(
                this,
                request,
                new CancellationSignal(),
                ContextCompat.getMainExecutor(this),
                new CredentialManagerCallback<GetCredentialResponse, GetCredentialException>() {
                    @Override
                    public void onResult(GetCredentialResponse response) {
                        handleGoogleCredential(response.getCredential());
                    }

                    @Override
                    public void onError(GetCredentialException e) {
                        googleButton.setEnabled(true);
                        showMessage(googleErrorMessage(e));
                    }
                });
    }

    private void handleGoogleCredential(Credential credential) {
        if (!(credential instanceof CustomCredential)
                || !GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL.equals(credential.getType())) {
            googleButton.setEnabled(true);
            showMessage("지원하지 않는 로그인 방식입니다");
            return;
        }
        String idToken;
        try {
            idToken = GoogleIdTokenCredential.createFrom(credential.getData()).getIdToken();
        } catch (Exception e) {
            googleButton.setEnabled(true);
            showMessage("구글 로그인에 실패했습니다");
            return;
        }
        auth.signInWithCredential(GoogleAuthProvider.getCredential(idToken, null))
                .addOnCompleteListener(this, task -> {
                    googleButton.setEnabled(true);
                    if (!task.isSuccessful()) {
                        showMessage(errorMessage(task.getException()));
                        return;
                    }
                    onSignedIn(auth.getCurrentUser(), "");
                });
    }

    private String googleErrorMessage(GetCredentialException e) {
        if (e instanceof GetCredentialCancellationException) {
            return "구글 로그인이 취소되었습니다";
        }
        if (e instanceof NoCredentialException) {
            return "기기에 로그인된 구글 계정이 없습니다. 계정을 추가한 뒤 다시 시도하세요";
        }
        return "구글 로그인에 실패했습니다: " + e.getMessage();
    }

    private void signIn() {
        String email = editEmail.getText().toString().trim();
        String password = editPassword.getText().toString();

        if (!Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            showMessage("올바른 이메일 주소를 입력하세요");
            return;
        }
        if (password.isEmpty()) {
            showMessage("비밀번호를 입력하세요");
            return;
        }

        loginButton.setEnabled(false);
        auth.signInWithEmailAndPassword(email, password)
                .addOnCompleteListener(this, task -> {
                    loginButton.setEnabled(true);
                    if (!task.isSuccessful()) {
                        showMessage(errorMessage(task.getException()));
                        return;
                    }
                    onSignedIn(auth.getCurrentUser(), email);
                });
    }

    /** Greets the user and moves on to the main screen after a successful login. */
    private void onSignedIn(FirebaseUser user, String fallbackName) {
        String name = (user != null && user.getDisplayName() != null
                && !user.getDisplayName().isEmpty())
                ? user.getDisplayName()
                : (fallbackName.isEmpty() && user != null && user.getEmail() != null
                        ? user.getEmail() : fallbackName);
        showMessage(name + "님, 환영합니다");
        startActivity(new Intent(this, com.example.spotmate.MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK | Intent.FLAG_ACTIVITY_CLEAR_TASK));
    }

    private String errorMessage(Exception e) {
        if (e instanceof FirebaseAuthInvalidUserException
                || e instanceof FirebaseAuthInvalidCredentialsException) {
            return "이메일 또는 비밀번호가 올바르지 않습니다";
        }
        if (e instanceof FirebaseTooManyRequestsException) {
            return "시도 횟수가 너무 많습니다. 잠시 후 다시 시도하세요";
        }
        if (e instanceof FirebaseNetworkException) {
            return "네트워크 연결을 확인하세요";
        }
        return "로그인에 실패했습니다: " + (e != null ? e.getMessage() : "알 수 없는 오류");
    }

    private void showMessage(String message) {
        Toast.makeText(this, message, Toast.LENGTH_SHORT).show();
    }
}
