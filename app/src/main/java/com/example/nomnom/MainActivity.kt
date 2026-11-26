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
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : AppCompatActivity() {

    private lateinit var adapter: TopEntryAdapter

    // Temporary data to show when Firestore entries are empty
    private val dummyEntries = listOf(
        FoodEntry("1", "Truffle Mushroom Risotto", "Friday Dinner", "Osteria Bellini", 5.0f),
        FoodEntry("2", "Pistachio Gelato", "Sunday Stroll", "Dolce Luna Bakery", 5.0f)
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

        // UI references
        val tvUsername = findViewById<TextView>(R.id.tvUsername)
        val tvEmail = findViewById<TextView>(R.id.tvEmail)
        val btnLogout = findViewById<LinearLayout>(R.id.btnLogout)
        val btnEditProfile = findViewById<LinearLayout>(R.id.btnEditProfile)
        val rvTopEntries = findViewById<RecyclerView>(R.id.rvTopEntries)

        // Bottom Navigation references
        val navJournal = findViewById<LinearLayout>(R.id.navJournal)
        val navAdd = findViewById<LinearLayout>(R.id.navAdd)
        // navHome and navAccount could also be wired

        // Setup RecyclerView
        rvTopEntries.layoutManager = LinearLayoutManager(this)
        adapter = TopEntryAdapter(emptyList())
        rvTopEntries.adapter = adapter

        // Fetch User Info
        val currentUser = FirebaseAuth.getInstance().currentUser
        if (currentUser != null) {
            tvEmail.text = currentUser.email

            val db = FirebaseFirestore.getInstance()
            db.collection("users").document(currentUser.uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        val username = document.getString("username") ?: "username"
                        tvUsername.text = username
                    } else {
                        tvUsername.text = currentUser.displayName ?: "Foodie"
                    }
                }
                .addOnFailureListener {
                    tvUsername.text = currentUser.displayName ?: "Foodie"
                }

            // Fetch Real Entries from Firestore
            db.collection("users").document(currentUser.uid).collection("entries")
                // .orderBy("rating", com.google.firebase.firestore.Query.Direction.DESCENDING)
                // .limit(2)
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
                                    rating = (doc.getDouble("rating") ?: 0.0).toFloat()
                                )
                            } catch (e: Exception) {
                                null
                            }
                        }
                        adapter.updateEntries(realEntries.take(2))
                    } else {
                        // Fallback to dummy entries for mockup if real data is empty
                        adapter.updateEntries(dummyEntries)
                    }
                }
                .addOnFailureListener {
                    adapter.updateEntries(dummyEntries)
                }
        }

        // Logout
        btnLogout.setOnClickListener {
            FirebaseAuth.getInstance().signOut()
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
        }

        // Edit Profile
        btnEditProfile.setOnClickListener {
            startActivity(Intent(this, EditProfileActivity::class.java))
        }

        // Bottom Navigation logic
        navJournal.setOnClickListener {
            startActivity(Intent(this, JournalActivity::class.java))
            // Depending on navigation architecture, you might finish() or just start
        }

        navAdd.setOnClickListener {
            startActivity(Intent(this, AddEntryActivity::class.java))
        }
    }
}
