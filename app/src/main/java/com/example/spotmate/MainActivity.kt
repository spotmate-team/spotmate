package com.example.spotmate

import android.content.Intent
import android.os.Bundle
import androidx.appcompat.app.AppCompatActivity
import com.example.spotmate.login.PWAuthActivity
import com.example.spotmate.ui.mypage.MyPageFragment
import com.google.firebase.auth.FirebaseAuth

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // 로그인 상태 확인
        if (FirebaseAuth.getInstance().currentUser == null) {
            startActivity(Intent(this, PWAuthActivity::class.java))
            finish()
            return
        }

        setContentView(R.layout.activity_main)

        // 최초 실행 시 마이페이지 Fragment 표시
        if (savedInstanceState == null) {
            supportFragmentManager.beginTransaction()
                .replace(R.id.fragment_container, MyPageFragment())
                .commit()
        }
    }
}