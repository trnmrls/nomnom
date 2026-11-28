package com.example.nomnom

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.os.Bundle
import android.view.View
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.RadioButton
import android.widget.RadioGroup
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar

class AddEntryActivity : AppCompatActivity() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private var editingEntryId: String? = null
    private var selectedPhotoUri: String? = null

    private val photoPicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                selectedPhotoUri = uri.toString()
                val entryPhoto = findViewById<ImageView>(R.id.entryPhoto)
                val photoPlaceholder = findViewById<LinearLayout>(R.id.photoPlaceholder)

                entryPhoto.setImageURI(uri)
                photoPlaceholder.visibility = View.GONE
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_add_entry)

        val dishNameInput = findViewById<EditText>(R.id.dishNameInput)
        val mealCategoryGroup = findViewById<RadioGroup>(R.id.mealCategoryGroup)
        val dateInput = findViewById<EditText>(R.id.dateInput)
        val timeInput = findViewById<EditText>(R.id.timeInput)
        val locationInput = findViewById<EditText>(R.id.locationInput)
        val ratingBar = findViewById<RatingBar>(R.id.entryRating)
        val ratingDescription = findViewById<TextView>(R.id.ratingDescription)
        val saveButton = findViewById<Button>(R.id.saveEntryButton)

        // BACK BUTTON
        findViewById<TextView>(R.id.backButton).setOnClickListener {
            finish()
        }

        // UPLOAD PHOTO
        findViewById<Button>(R.id.uploadPhotoButton).setOnClickListener {
            photoPicker.launch("image/*")
        }

        // DATE PICKER
        dateInput.setOnClickListener {
            val calendar = Calendar.getInstance()
            DatePickerDialog(
                this,
                { _, selectedYear, selectedMonth, selectedDay ->
                    dateInput.setText("%02d/%02d/%04d".format(selectedMonth + 1, selectedDay, selectedYear))
                },
                calendar.get(Calendar.YEAR),
                calendar.get(Calendar.MONTH),
                calendar.get(Calendar.DAY_OF_MONTH)
            ).show()
        }

        // TIME PICKER
        timeInput.setOnClickListener {
            val calendar = Calendar.getInstance()
            TimePickerDialog(
                this,
                { _, selectedHour, selectedMinute ->
                    val displayHour = if (selectedHour % 12 == 0) 12 else selectedHour % 12
                    val amPm = if (selectedHour < 12) "AM" else "PM"
                    timeInput.setText("%02d:%02d %s".format(displayHour, selectedMinute, amPm))
                },
                calendar.get(Calendar.HOUR_OF_DAY),
                calendar.get(Calendar.MINUTE),
                false
            ).show()
        }

        // STAR RATING
        ratingBar.rating = 0f
        ratingBar.setOnRatingBarChangeListener { _, rating, _ ->
            ratingDescription.text = when (rating.toInt()) {
                1 -> "Not my favorite"
                2 -> "Could be better"
                3 -> "Pretty good!"
                4 -> "Really delicious!"
                5 -> "Absolutely delicious!"
                else -> "Tap a star to rate your meal"
            }
        }

        // CHECK IF EDITING AN EXISTING ENTRY (UPDATE MODE)
        editingEntryId = intent.getStringExtra("ENTRY_ID")
        if (editingEntryId != null) {
            saveButton.text = "Update Entry"
            dishNameInput.setText(intent.getStringExtra("ENTRY_NAME") ?: "")
            locationInput.setText(intent.getStringExtra("ENTRY_LOCATION") ?: "")
            dateInput.setText(intent.getStringExtra("ENTRY_DATE") ?: "")
            timeInput.setText(intent.getStringExtra("ENTRY_TIME") ?: "")
            ratingBar.rating = intent.getFloatExtra("ENTRY_RATING", 0f)

            val existingCategory = intent.getStringExtra("ENTRY_CATEGORY") ?: ""
            for (i in 0 until mealCategoryGroup.childCount) {
                val child = mealCategoryGroup.getChildAt(i)
                if (child is RadioButton && child.text.toString().equals(existingCategory, ignoreCase = true)) {
                    child.isChecked = true
                    break
                }
            }

            selectedPhotoUri = intent.getStringExtra("ENTRY_PHOTO")
            if (!selectedPhotoUri.isNullOrEmpty()) {
                try {
                    findViewById<ImageView>(R.id.entryPhoto).setImageURI(Uri.parse(selectedPhotoUri))
                    findViewById<LinearLayout>(R.id.photoPlaceholder).visibility = View.GONE
                } catch (_: Exception) { }
            }
        }

        // SAVE OR UPDATE TO FIRESTORE
        saveButton.setOnClickListener {
            if (validateEntry()) {
                saveEntryToFirestore()
            }
        }
    }

    private fun saveEntryToFirestore() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Toast.makeText(this, "You must be logged in to save entries", Toast.LENGTH_SHORT).show()
            return
        }

        val name = findViewById<EditText>(R.id.dishNameInput).text.toString().trim()
        val mealCategoryGroup = findViewById<RadioGroup>(R.id.mealCategoryGroup)
        val selectedRadio = findViewById<RadioButton>(mealCategoryGroup.checkedRadioButtonId)
        val category = selectedRadio.text.toString().trim()
        val date = findViewById<EditText>(R.id.dateInput).text.toString().trim()
        val time = findViewById<EditText>(R.id.timeInput).text.toString().trim()
        val location = findViewById<EditText>(R.id.locationInput).text.toString().trim()
        val rating = findViewById<RatingBar>(R.id.entryRating).rating.toDouble()

        val entryData = hashMapOf<String, Any?>(
            "name" to name,
            "category" to category,
            "date" to date,
            "time" to time,
            "location" to location,
            "rating" to rating,
            "photoUri" to selectedPhotoUri
        )

        val entriesRef = db.collection("users").document(uid).collection("entries")

        if (editingEntryId == null) {
            // CREATE NEW ENTRY
            entriesRef.add(entryData)
                .addOnSuccessListener {
                    Toast.makeText(this, "Meal saved!", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Error saving meal: ${e.message}", Toast.LENGTH_LONG).show()
                }
        } else {
            // UPDATE EXISTING ENTRY
            entriesRef.document(editingEntryId!!)
                .update(entryData)
                .addOnSuccessListener {
                    Toast.makeText(this, "Meal updated!", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Error updating meal: ${e.message}", Toast.LENGTH_LONG).show()
                }
        }
    }

    private fun validateEntry(): Boolean {
        val dishName = findViewById<EditText>(R.id.dishNameInput)
        val mealCategory = findViewById<RadioGroup>(R.id.mealCategoryGroup)
        val date = findViewById<EditText>(R.id.dateInput)
        val time = findViewById<EditText>(R.id.timeInput)
        val location = findViewById<EditText>(R.id.locationInput)
        val rating = findViewById<RatingBar>(R.id.entryRating)

        if (dishName.text.toString().trim().isEmpty()) {
            dishName.error = "Please enter a dish name"
            dishName.requestFocus()
            return false
        }
        if (mealCategory.checkedRadioButtonId == -1) {
            Toast.makeText(this, "Please select a meal category", Toast.LENGTH_SHORT).show()
            return false
        }
        if (date.text.toString().trim().isEmpty()) {
            date.error = "Please select a date"
            date.requestFocus()
            return false
        }
        if (time.text.toString().trim().isEmpty()) {
            time.error = "Please select a time"
            time.requestFocus()
            return false
        }
        if (location.text.toString().trim().isEmpty()) {
            location.error = "Please enter a location"
            location.requestFocus()
            return false
        }
        if (rating.rating == 0f) {
            Toast.makeText(this, "Please rate your food", Toast.LENGTH_SHORT).show()
            return false
        }
        return true
    }
}