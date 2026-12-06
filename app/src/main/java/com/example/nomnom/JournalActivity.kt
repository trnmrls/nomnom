package com.example.nomnom

import android.app.Dialog
import android.content.Intent
import android.content.res.ColorStateList
import android.os.Bundle
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.Button
import android.widget.EditText
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.widget.addTextChangedListener
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import com.google.android.material.bottomnavigation.BottomNavigationView
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

class JournalActivity : AppCompatActivity() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()
    private var entriesListener: ListenerRegistration? = null

    private val foodEntries = mutableListOf<FoodEntry>()

    private lateinit var adapter: FoodEntryAdapter
    private lateinit var emptyJournalContainer: View

    private var selectedCategory = "All"
    private var searchQuery = ""

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_journal)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        // BOTTOM NAVIGATION BAR
        val bottomNavigation = findViewById<BottomNavigationView>(R.id.bottomNavigation)
        bottomNavigation.selectedItemId = R.id.nav_journal

        bottomNavigation.setOnItemSelectedListener { item ->
            when (item.itemId) {
                R.id.nav_home -> {
                    startActivity(Intent(this, WelcomeActivity::class.java))
                    finish()
                    true
                }
                R.id.nav_journal -> true
                R.id.nav_add -> {
                    startActivity(Intent(this, AddEntryActivity::class.java))
                    true
                }
                R.id.nav_profile -> {
                    startActivity(Intent(this, UserProfileActivity::class.java))
                    finish()
                    true
                }
                else -> false
            }
        }

        // CREATE: ADD ENTRY NAVIGATION
        findViewById<Button>(R.id.addMealButton).setOnClickListener {
            startActivity(Intent(this, AddEntryActivity::class.java))
        }

        // RECYCLERVIEW
        val recyclerView = findViewById<RecyclerView>(R.id.foodRecyclerView)
        emptyJournalContainer = findViewById(R.id.emptyJournalContainer)

        adapter = FoodEntryAdapter(
            entries = emptyList(),
            onItemClick = { entry ->
                // UPDATE: OPEN ADD/EDIT SCREEN WITH EXISTING DATA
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
            },
            onDeleteClick = { entry ->
                showDeleteDialog(entry)
            }
        )

        recyclerView.layoutManager = LinearLayoutManager(this)
        recyclerView.adapter = adapter

        // SEARCH BAR
        findViewById<EditText>(R.id.searchMeals).addTextChangedListener { text ->
            searchQuery = text.toString()
            updateJournal()
        }

        // MEAL CATEGORY FILTERS
        setupFilter(R.id.filterAll, "All")
        setupFilter(R.id.filterBreakfast, "Breakfast")
        setupFilter(R.id.filterLunch, "Lunch")
        setupFilter(R.id.filterDinner, "Dinner")
        setupFilter(R.id.filterSnack, "Snack")

        updateFilterButtons()
        listenToFirestoreEntries()
    }

    override fun onResume() {
        super.onResume()
        findViewById<BottomNavigationView>(R.id.bottomNavigation).selectedItemId = R.id.nav_journal
    }

    // READ: REAL-TIME FIRESTORE LISTENER
    private fun listenToFirestoreEntries() {
        val currentUser = auth.currentUser
        if (currentUser == null) {
            startActivity(Intent(this, LoginActivity::class.java))
            finish()
            return
        }

        entriesListener = db.collection("users")
            .document(currentUser.uid)
            .collection("entries")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    Toast.makeText(this, "Error loading entries: ${error.message}", Toast.LENGTH_SHORT).show()
                    return@addSnapshotListener
                }

                foodEntries.clear()
                if (snapshot != null) {
                    for (doc in snapshot.documents.reversed()) {
                        val entry = FoodEntry(
                            id = doc.id,
                            name = doc.getString("name") ?: "",
                            category = doc.getString("category") ?: "",
                            location = doc.getString("location") ?: "",
                            rating = (doc.getDouble("rating") ?: 0.0).toFloat(),
                            photoUri = doc.getString("photoUri"),
                            date = doc.getString("date") ?: "",
                            time = doc.getString("time") ?: ""
                        )
                        foodEntries.add(entry)
                    }
                }
                updateJournal()
            }
    }

    override fun onDestroy() {
        super.onDestroy()
        entriesListener?.remove()
    }

    private fun setupFilter(buttonId: Int, category: String) {
        findViewById<Button>(buttonId).setOnClickListener {
            selectedCategory = category
            updateFilterButtons()
            updateJournal()
        }
    }

    private fun updateFilterButtons() {
        val filters = mapOf(
            R.id.filterAll to "All",
            R.id.filterBreakfast to "Breakfast",
            R.id.filterLunch to "Lunch",
            R.id.filterDinner to "Dinner",
            R.id.filterSnack to "Snack"
        )

        filters.forEach { (id, category) ->
            val button = findViewById<Button>(id)
            val selected = category == selectedCategory

            button.backgroundTintList = ColorStateList.valueOf(
                getColor(if (selected) R.color.primary else R.color.card_peach)
            )
            button.setTextColor(
                getColor(if (selected) R.color.white else R.color.text_primary)
            )
        }
    }

    private fun updateJournal() {
        val filteredEntries = foodEntries.filter { entry ->
            val matchesCategory = selectedCategory == "All" ||
                    entry.category.equals(selectedCategory, ignoreCase = true)

            val matchesSearch = entry.name.contains(searchQuery, ignoreCase = true) ||
                    entry.location.contains(searchQuery, ignoreCase = true)

            matchesCategory && matchesSearch
        }

        adapter.updateEntries(filteredEntries)
        emptyJournalContainer.visibility = if (filteredEntries.isEmpty()) View.VISIBLE else View.GONE
    }

    // DELETE: REMOVE DOCUMENT FROM FIRESTORE
    private fun showDeleteDialog(entry: FoodEntry) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_delete_entry)
        dialog.window?.setBackgroundDrawableResource(android.R.color.transparent)

        dialog.findViewById<Button>(R.id.confirmDeleteButton).setOnClickListener {
            val uid = auth.currentUser?.uid ?: return@setOnClickListener

            db.collection("users")
                .document(uid)
                .collection("entries")
                .document(entry.id)
                .delete()
                .addOnSuccessListener {
                    Toast.makeText(this, "Entry deleted", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Failed to delete: ${e.message}", Toast.LENGTH_SHORT).show()
                    dialog.dismiss()
                }
        }

        dialog.findViewById<Button>(R.id.cancelDeleteButton).setOnClickListener {
            dialog.dismiss()
        }

        dialog.show()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.88).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }
}