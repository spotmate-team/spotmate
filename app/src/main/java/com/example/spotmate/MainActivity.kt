package com.example.spotmate

import android.content.Intent
import android.os.Bundle
import android.view.View
import androidx.appcompat.app.AppCompatActivity
import androidx.core.graphics.Insets
import androidx.core.view.ViewCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import com.example.spotmate.login.NicknameSetupActivity
import com.example.spotmate.login.PWAuthActivity
import com.example.spotmate.social.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Auto login: Firebase keeps the session, so a non-null user means we are still signed in.
        val user = FirebaseAuth.getInstance().currentUser
        if (user == null) {
            startActivity(Intent(this, PWAuthActivity::class.java))
            finish()
            return
        }

        // People without a users/{uid} profile (Google login, older accounts) have no nickname yet,
        // so friend search cannot find them. Ask for one first. If the check fails (e.g. offline),
        // don't lock anybody out: just show the main screen.
        FirebaseFirestore.getInstance()
            .collection(UserProfile.COLLECTION)
            .document(user.uid)
            .get()
            .addOnSuccessListener { snapshot ->
                if (snapshot.exists()) {
                    showMain()
                } else {
                    startActivity(
                        Intent(this, NicknameSetupActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
                    )
                }
            }
            .addOnFailureListener { showMain() }
    }

    private fun showMain() {
        WindowCompat.enableEdgeToEdge(window)
        setContentView(R.layout.activity_main)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(R.id.main)) { v, insets ->
            val systemBars: Insets = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<View>(R.id.sign_out_button).setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            startActivity(
                Intent(this@MainActivity, PWAuthActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK)
            )
        }
    }
}
