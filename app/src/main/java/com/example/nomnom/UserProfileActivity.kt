package com.example.nomnom

import android.app.AlertDialog
import android.content.Intent
import android.content.res.ColorStateList
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.util.Base64
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.SetOptions

class UserProfileActivity : AppCompatActivity() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_userprofile)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, 0)
            insets
        }

        setupPalatePreferences()

        findViewById<Button>(R.id.editProfileButton).setOnClickListener {
            // Update EditProfileActivity::class.java if your Edit Information screen has a different class name
            try {
                startActivity(Intent(this, Class.forName("com.example.nomnom.EditProfileActivity")))
            } catch (_: Exception) {
                Toast.makeText(this, "Opening Edit Information...", Toast.LENGTH_SHORT).show()
            }
        }

        findViewById<Button>(R.id.logoutButton).setOnClickListener {
            auth.signOut()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNavigation.selectedItemId = R.id.nav_profile

        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, WelcomeActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_journal -> {
                    startActivity(Intent(this, JournalActivity::class.java))
                    overridePendingTransition(0, 0)
                    finish()
                    true
                }
                R.id.nav_add -> {
                    startActivity(Intent(this, AddEntryActivity::class.java))
                    false
                }
                R.id.nav_profile -> true
                else -> false
            }
        }
    }

    override fun onResume() {
        super.onResume()
        loadUserProfileAndStats()
    }

    private fun loadUserProfileAndStats() {
        val user = auth.currentUser ?: return
        val uid = user.uid

        val usernameText = findViewById<TextView>(R.id.profileUsername)
        val emailText = findViewById<TextView>(R.id.profileEmail)
        val entriesCountText = findViewById<TextView>(R.id.profileEntriesCount)
        val avatarImage = findViewById<ImageView>(R.id.profileAvatar)

        emailText.text = user.email ?: ""

        db.collection("users").document(uid).get()
            .addOnSuccessListener { doc ->
                val username = doc.getString("username")
                if (!username.isNullOrEmpty()) {
                    usernameText.text = username
                }
                val photoBase64 = doc.getString("profilePhoto")
                if (!photoBase64.isNullOrEmpty()) {
                    try {
                        val bytes = Base64.decode(photoBase64, Base64.DEFAULT)
                        val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                        if (bitmap != null) avatarImage.setImageBitmap(bitmap)
                    } catch (_: Exception) {
                    }
                }
            }

        db.collection("users").document(uid).collection("entries").get()
            .addOnSuccessListener { snapshots ->
                val count = snapshots.size()
                entriesCountText.text = if (count == 1) "1 Meal Logged" else "$count Meals Logged"
            }
    }

    private fun setupPalatePreferences() {
        val uid = auth.currentUser?.uid ?: return
        val userDocRef = db.collection("users").document(uid)

        val chipGroup = findViewById<ChipGroup>(R.id.palateChipGroup)
        val btnAdd = findViewById<TextView>(R.id.btnAddPreference)
        val currentPreferences = mutableListOf<String>()

        fun renderPreferenceChips() {
            chipGroup.removeAllViews()
            val listToShow = if (currentPreferences.isEmpty()) {
                listOf("Filipino", "Japanese", "Sweet tooth", "Coffee lover")
            } else {
                currentPreferences
            }

            listToShow.forEach { pref ->
                val chip = Chip(this).apply {
                    text = pref
                    isCloseIconVisible = currentPreferences.isNotEmpty()
                    chipBackgroundColor = ColorStateList.valueOf(Color.parseColor("#F4E2DA"))
                    setTextColor(Color.parseColor("#C24F3A"))
                    closeIconTint = ColorStateList.valueOf(Color.parseColor("#C24F3A"))
                    chipStrokeWidth = 0f

                    setOnCloseIconClickListener {
                        currentPreferences.remove(pref)
                        userDocRef.set(
                            hashMapOf("palatePreferences" to currentPreferences),
                            SetOptions.merge()
                        )
                        renderPreferenceChips()
                    }
                }
                chipGroup.addView(chip)
            }
        }

        userDocRef.get().addOnSuccessListener { doc ->
            @Suppress("UNCHECKED_CAST")
            val saved = doc.get("palatePreferences") as? List<String>
            if (!saved.isNullOrEmpty()) {
                currentPreferences.clear()
                currentPreferences.addAll(saved)
            }
            renderPreferenceChips()
        }

        btnAdd.setOnClickListener {
            val input = EditText(this).apply {
                hint = "e.g. Spicy food, Ramen, Pastry"
                setPadding(48, 32, 48, 32)
            }

            AlertDialog.Builder(this)
                .setTitle("Add Palate Preference")
                .setMessage("What flavors or cuisines do you love?")
                .setView(input)
                .setPositiveButton("Add") { _, _ ->
                    val newPref = input.text.toString().trim()
                    if (newPref.isNotEmpty() && !currentPreferences.contains(newPref)) {
                        currentPreferences.add(newPref)
                        userDocRef.set(
                            hashMapOf("palatePreferences" to currentPreferences),
                            SetOptions.merge()
                        )
                        renderPreferenceChips()
                    }
                }
                .setNegativeButton("Cancel", null)
                .show()
        }
    }
}