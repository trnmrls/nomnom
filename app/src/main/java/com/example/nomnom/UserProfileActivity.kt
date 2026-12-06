package com.example.nomnom

import android.content.Intent
import android.os.Bundle
import android.widget.LinearLayout
import android.widget.TextView
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class UserProfileActivity : AppCompatActivity() {

    private lateinit var adapter: TopEntryAdapter

    private val dummyEntries = listOf(
        FoodEntry("1", "Truffle Mushroom Risotto", "Dinner", "Osteria Bellini", 5.0f),
        FoodEntry("2", "Pistachio Gelato", "Snack", "Dolce Luna Bakery", 5.0f),
        FoodEntry("3", "Golden Turmeric Salmon", "Lunch", "The Coastal Table", 4.8f)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_userprofile)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val tvUsername = findViewById<TextView>(R.id.tvUsername)
        val tvEmail = findViewById<TextView>(R.id.tvEmail)
        val btnLogout = findViewById<LinearLayout>(R.id.btnLogout)
        val btnEditProfile = findViewById<LinearLayout>(R.id.btnEditProfile)
        val rvTopEntries = findViewById<RecyclerView>(R.id.rvTopEntries)

        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNavigation.selectedItemId = R.id.nav_profile

        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, WelcomeActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_journal -> {
                    startActivity(Intent(this, JournalActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_add -> {
                    startActivity(Intent(this, AddEntryActivity::class.java))
                    true
                }
                R.id.nav_profile -> true
                else -> false
            }
        }

        rvTopEntries.layoutManager = LinearLayoutManager(this)
        adapter = TopEntryAdapter(emptyList()) { entry ->
            val intent = Intent(this, AddEntryActivity::class.java).apply {
                putExtra("ENTRY_ID", entry.id)
                putExtra("ENTRY_NAME", entry.name)
                putExtra("ENTRY_CATEGORY", entry.category)
                putExtra("ENTRY_LOCATION", entry.location)
                putExtra("ENTRY_RATING", entry.rating)
                putExtra("ENTRY_DATE", entry.date)
                putExtra("ENTRY_TIME", entry.time)
                putExtra("ENTRY_PHOTO", entry.photoUri)
            }
            startActivity(intent)
        }
        rvTopEntries.adapter = adapter

        btnLogout.setOnClickListener {
            getSharedPreferences("LoginPrefs", MODE_PRIVATE)
                .edit()
                .putBoolean("isRemembered", false)
                .apply()

            FirebaseAuth.getInstance().signOut()
            val intent = Intent(this, LoginActivity::class.java)
            intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            startActivity(intent)
            finish()
        }

        btnEditProfile.setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }

        findViewById<LinearLayout>(R.id.btnAddEntryProfile)?.setOnClickListener {
            startActivity(Intent(this, AddEntryActivity::class.java))
        }
    }

    override fun onResume() {
        super.onResume()

        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_profile

        val tvUsername = findViewById<TextView>(R.id.tvUsername)
        val tvEmail = findViewById<TextView>(R.id.tvEmail)
        val tvBio = findViewById<TextView>(R.id.tvBio)

        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            tvEmail.text = currentUser.email

            val db = FirebaseFirestore.getInstance()

            db.collection("users").document(currentUser.uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        val username = document.getString("username") ?: "username"
                        val bio = document.getString("bio") ?: "Collecting good food & little joys."

                        tvUsername.text = username
                        tvBio?.text = bio
                    } else {
                        tvUsername.text = currentUser.displayName ?: "Foodie"
                    }
                }
                .addOnFailureListener {
                    tvUsername.text = currentUser.displayName ?: "Foodie"
                }

            db.collection("users").document(currentUser.uid).collection("entries")
                .get()
                .addOnSuccessListener { querySnapshot ->
                    if (!querySnapshot.isEmpty) {
                        val realEntries = querySnapshot.documents.mapNotNull { doc ->
                            try {
                                FoodEntry(
                                    id = doc.id,
                                    name = doc.getString("name") ?: "",
                                    category = doc.getString("category") ?: "",
                                    location = doc.getString("location") ?: "",
                                    rating = (doc.getDouble("rating") ?: 0.0).toFloat(),
                                    photoUri = doc.getString("photoUri"),
                                    date = doc.getString("date") ?: "",
                                    time = doc.getString("time") ?: ""
                                )
                            } catch (_: Exception) {
                                null
                            }
                        }
                        // Truly sort by highest rating descending and take top 3
                        val sortedTopEntries = realEntries.sortedByDescending { it.rating }
                        adapter.updateEntries(sortedTopEntries.take(3))
                    } else {
                        adapter.updateEntries(dummyEntries.take(3))
                    }
                }
                .addOnFailureListener {
                    adapter.updateEntries(dummyEntries.take(3))
                }
        }
    }
}
