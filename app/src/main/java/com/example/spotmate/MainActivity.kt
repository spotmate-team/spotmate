package com.example.spotmate

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.spotmate.login.NicknameSetupActivity
import com.example.spotmate.login.PWAuthActivity
import com.example.spotmate.social.UserProfile
import com.example.spotmate.ui.mypage.MyPageFragment
import com.example.spotmate.spotmap.SpotMapActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import android.graphics.Color
import android.view.View
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 로그인 상태 확인
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            startActivity(Intent(this, PWAuthActivity::class.java))
            finish()
            return
        }

        // The container must exist right away: after a rotation the fragment is restored before
        // the profile check below returns.
        setContentView(R.layout.activity_main)

        // People without a nickname (Google login, older accounts) cannot be found by friend
        // search, so ask for one first. The profile may exist without it (My Page saves the
        // introduction there). If the check fails (e.g. offline), don't lock anybody out.
        FirebaseFirestore.getInstance()
            .collection(UserProfile.COLLECTION)
            .document(user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.getString(UserProfile.FIELD_NICKNAME) != null) {
                    if (intent.getBooleanExtra("show_mypage", false)) {
                        showMyPage()
                    } else {
                        showHome()
                    }
                } else {
                    startActivity(
                        Intent(this, NicknameSetupActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                }
            }
            .addOnFailureListener {
                if (intent.getBooleanExtra("show_mypage", false)) {
                    showMyPage()
                } else {
                    showHome()
                }
            }
    }

    // 최초 실행 시 마이페이지 Fragment 표시
    private fun showHome() {
        if (isDestroyed) return

        startActivity(Intent(this, SpotMapActivity::class.java))
        finish()
    }

    private fun showMyPage() {
        if (isDestroyed) return

        setContentView(R.layout.activity_main)

        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, MyPageFragment())
            .commit()

        window.navigationBarColor = Color.WHITE
        WindowCompat.getInsetsController(window, window.decorView)
            .isAppearanceLightNavigationBars = true

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.fragment_container)) { view, insets ->
            val bars = insets.getInsets(WindowInsetsCompat.Type.navigationBars())

            view.setPadding(
                0,
                0,
                0,
                bars.bottom
            )

            insets
        }
    }
}
