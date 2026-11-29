package com.example.nomnom

import android.content.Intent
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class WelcomeActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_welcome)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        findViewById<Button>(R.id.startJournalingButton).setOnClickListener {
            startActivity(Intent(this, JournalActivity::class.java))
            finish()
        }

        findViewById<LinearLayout>(R.id.navJournal).setOnClickListener {
            startActivity(Intent(this, JournalActivity::class.java))
            finish()
        }

        findViewById<LinearLayout>(R.id.navAdd).setOnClickListener {
            startActivity(Intent(this, AddEntryActivity::class.java))
        }

        findViewById<LinearLayout>(R.id.navAccount).setOnClickListener {
            startActivity(Intent(this, UserProfileActivity::class.java))
            finish()
        }
    }
}