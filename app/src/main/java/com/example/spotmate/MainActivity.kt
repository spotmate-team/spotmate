package com.example.spotmate

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.spotmate.login.NicknameSetupActivity
import com.example.spotmate.login.PWAuthActivity
import com.example.spotmate.social.UserProfile
import com.example.spotmate.ui.mypage.MyPageFragment
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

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
                    showMyPage()
                } else {
                    startActivity(
                        Intent(this, NicknameSetupActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                }
            }
            .addOnFailureListener { showMyPage() }
    }

    // 최초 실행 시 마이페이지 Fragment 표시
    private fun showMyPage() {
        if (isDestroyed || supportFragmentManager.findFragmentById(R.id.fragment_container) != null) {
            return
        }
        // The result can arrive while the app is in the background.
        supportFragmentManager.beginTransaction()
            .replace(R.id.fragment_container, MyPageFragment())
            .commitAllowingStateLoss()
    }
}
