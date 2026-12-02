package com.example.nomnom

import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.location.Geocoder
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.widget.ArrayAdapter
import android.widget.Button
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.ListView
import android.widget.RatingBar
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONArray
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.tileprovider.tilesource.XYTileSource
import org.osmdroid.util.GeoPoint
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import org.osmdroid.views.overlay.Marker
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.util.Calendar
import java.util.Locale

class AddEntryActivity : AppCompatActivity() {

    private val auth = FirebaseAuth.getInstance()
    private val db = FirebaseFirestore.getInstance()

    private var editingEntryId: String? = null
    private var encodedPhotoBase64: String? = null
    private var selectedMealCategory: String = ""

    private data class BranchResult(
        val displayName: String,
        val shortName: String,
        val lat: Double,
        val lon: Double
    )

    private val photoPicker =
        registerForActivityResult(ActivityResultContracts.GetContent()) { uri ->
            if (uri != null) {
                val entryPhoto = findViewById<ImageView>(R.id.entryPhoto)
                val photoPlaceholder = findViewById<LinearLayout>(R.id.photoPlaceholder)

                entryPhoto.setImageURI(uri)
                photoPlaceholder.visibility = View.GONE
                encodedPhotoBase64 = compressUriToBase64(uri)
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Configuration.getInstance().userAgentValue = "NomNomFoodJournalApp/1.0"
        setContentView(R.layout.activity_add_entry)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val screenTitle = findViewById<TextView>(R.id.screenTitle)
        val dishNameInput = findViewById<EditText>(R.id.dishNameInput)
        val dateInput = findViewById<EditText>(R.id.dateInput)
        val timeInput = findViewById<EditText>(R.id.timeInput)
        val locationInput = findViewById<EditText>(R.id.locationInput)
        val ratingBar = findViewById<RatingBar>(R.id.entryRating)
        val ratingDescription = findViewById<TextView>(R.id.ratingDescription)
        val saveButton = findViewById<Button>(R.id.saveEntryButton)
        val deleteButton = findViewById<Button>(R.id.deleteEntryButton)

        findViewById<TextView>(R.id.backButton).setOnClickListener { finish() }

        findViewById<Button>(R.id.uploadPhotoButton).setOnClickListener {
            photoPicker.launch("image/*")
        }

        setupCategoryPills()

        locationInput.setOnClickListener {
            showMapPickerDialog(locationInput)
        }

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

        ratingBar.rating = 0f
        ratingBar.setOnRatingBarChangeListener { _, rating, _ ->
            ratingDescription.text = when (rating.toInt()) {
                1 -> "Not my favorite"
                2 -> "Could be better"
                3 -> "Pretty good!"
                4 -> "Really delicious!"
                5 -> "Absolutely delicious!"
                else -> "Tap a star to rate"
            }
        }

        editingEntryId = intent.getStringExtra("ENTRY_ID")
        if (editingEntryId != null) {
            screenTitle.text = "Edit your meal"
            saveButton.text = "Save Meal Entry  ✓"
            deleteButton.visibility = View.VISIBLE

            dishNameInput.setText(intent.getStringExtra("ENTRY_NAME") ?: "")
            locationInput.setText(intent.getStringExtra("ENTRY_LOCATION") ?: "")
            dateInput.setText(intent.getStringExtra("ENTRY_DATE") ?: "")
            timeInput.setText(intent.getStringExtra("ENTRY_TIME") ?: "")
            ratingBar.rating = intent.getFloatExtra("ENTRY_RATING", 0f)

            val existingCategory = intent.getStringExtra("ENTRY_CATEGORY") ?: ""
            if (existingCategory.isNotEmpty()) {
                selectedMealCategory = existingCategory
                updateCategoryPillUI()
            }

            encodedPhotoBase64 = intent.getStringExtra("ENTRY_PHOTO")
            if (!encodedPhotoBase64.isNullOrEmpty()) {
                decodeBase64ToBitmap(encodedPhotoBase64!!)?.let { bitmap ->
                    findViewById<ImageView>(R.id.entryPhoto).setImageBitmap(bitmap)
                    findViewById<LinearLayout>(R.id.photoPlaceholder).visibility = View.GONE
                }
            }

            deleteButton.setOnClickListener {
                val uid = auth.currentUser?.uid ?: return@setOnClickListener
                db.collection("users").document(uid)
                    .collection("entries").document(editingEntryId!!)
                    .delete()
                    .addOnSuccessListener {
                        Toast.makeText(this, "Entry deleted", Toast.LENGTH_SHORT).show()
                        finish()
                    }
            }
        }

        saveButton.setOnClickListener {
            if (validateEntry()) {
                saveEntryToFirestore()
            }
        }
    }

    private fun setupCategoryPills() {
        val pillMap = mapOf(
            R.id.btnCatBreakfast to "Breakfast",
            R.id.btnCatLunch to "Lunch",
            R.id.btnCatDinner to "Dinner",
            R.id.btnCatSnack to "Snack"
        )
        pillMap.forEach { (id, category) ->
            findViewById<Button>(id).setOnClickListener {
                selectedMealCategory = category
                updateCategoryPillUI()
            }
        }
    }

    private fun updateCategoryPillUI() {
        val pillMap = mapOf(
            R.id.btnCatBreakfast to "Breakfast",
            R.id.btnCatLunch to "Lunch",
            R.id.btnCatDinner to "Dinner",
            R.id.btnCatSnack to "Snack"
        )
        pillMap.forEach { (id, category) ->
            val btn = findViewById<Button>(id)
            val isSelected = category.equals(selectedMealCategory, ignoreCase = true)
            btn.backgroundTintList = ColorStateList.valueOf(
                Color.parseColor(if (isSelected) "#F4E2DA" else "#F5EFEA")
            )
            btn.setTextColor(
                Color.parseColor(if (isSelected) "#C24F3A" else "#6E6A63")
            )
        }
    }

    private fun showMapPickerDialog(locationInput: EditText) {
        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_map_picker)

        val etSearchBranch = dialog.findViewById<EditText>(R.id.etSearchBranch)
        val btnSearchBranch = dialog.findViewById<Button>(R.id.btnSearchBranch)
        val lvBranchResults = dialog.findViewById<ListView>(R.id.lvBranchResults)
        val mapView = dialog.findViewById<MapView>(R.id.osmMapView)
        val tvSelectedAddress = dialog.findViewById<TextView>(R.id.tvSelectedAddress)
        val btnConfirm = dialog.findViewById<Button>(R.id.btnConfirmLocation)
        val btnCancel = dialog.findViewById<Button>(R.id.btnCancelMap)

        val cleanStreetTileSource = XYTileSource(
            "CartoVoyager",
            0,
            19,
            256,
            ".png",
            arrayOf(
                "https://a.basemaps.cartocdn.com/rastertiles/voyager/",
                "https://b.basemaps.cartocdn.com/rastertiles/voyager/",
                "https://c.basemaps.cartocdn.com/rastertiles/voyager/"
            )
        )
        mapView.setTileSource(cleanStreetTileSource)
        mapView.setMultiTouchControls(true)

        val defaultPoint = GeoPoint(14.6507, 120.9830)
        mapView.controller.setZoom(15.0)
        mapView.controller.setCenter(defaultPoint)

        val marker = Marker(mapView).apply {
            position = defaultPoint
            setAnchor(Marker.ANCHOR_CENTER, Marker.ANCHOR_BOTTOM)
            title = "Selected Location"
        }
        mapView.overlays.add(marker)

        var pickedLocationText = ""
        val branchResults = mutableListOf<BranchResult>()

        btnSearchBranch.setOnClickListener {
            val query = etSearchBranch.text.toString().trim()
            if (query.isEmpty()) {
                etSearchBranch.error = "Enter a restaurant or branch name"
                return@setOnClickListener
            }

            btnSearchBranch.isEnabled = false
            btnSearchBranch.text = "..."

            Thread {
                val results = searchRestaurantBranches(query)
                runOnUiThread {
                    btnSearchBranch.isEnabled = true
                    btnSearchBranch.text = "Search"
                    branchResults.clear()
                    branchResults.addAll(results)

                    if (branchResults.isEmpty()) {
                        lvBranchResults.visibility = View.GONE
                        Toast.makeText(this, "No branches found. Try adding the city name.", Toast.LENGTH_SHORT).show()
                    } else {
                        val labels = branchResults.map { it.displayName }
                        lvBranchResults.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
                        lvBranchResults.visibility = View.VISIBLE
                    }
                }
            }.start()
        }

        lvBranchResults.setOnItemClickListener { _, _, position, _ ->
            val chosen = branchResults[position]
            val point = GeoPoint(chosen.lat, chosen.lon)
            marker.position = point
            marker.title = chosen.shortName
            mapView.controller.animateTo(point)
            mapView.controller.setZoom(17.0)
            mapView.invalidate()

            pickedLocationText = chosen.shortName
            tvSelectedAddress.text = "Selected: ${chosen.shortName}"
            lvBranchResults.visibility = View.GONE
        }

        val receiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                marker.position = p
                mapView.invalidate()
                pickedLocationText = resolveAddressFromPoint(p)
                tvSelectedAddress.text = "Selected: $pickedLocationText"
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        }
        mapView.overlays.add(MapEventsOverlay(receiver))

        btnConfirm.setOnClickListener {
            if (pickedLocationText.isEmpty()) {
                Toast.makeText(this, "Search a branch or tap the map first", Toast.LENGTH_SHORT).show()
            } else {
                locationInput.setText(pickedLocationText)
                locationInput.error = null
                mapView.onPause()
                dialog.dismiss()
            }
        }

        btnCancel.setOnClickListener {
            mapView.onPause()
            dialog.dismiss()
        }

        dialog.setOnDismissListener { mapView.onPause() }
        dialog.show()
        mapView.onResume()
        dialog.window?.setLayout(
            (resources.displayMetrics.widthPixels * 0.94).toInt(),
            WindowManager.LayoutParams.WRAP_CONTENT
        )
    }

    private fun searchRestaurantBranches(query: String): List<BranchResult> {
        val list = mutableListOf<BranchResult>()
        try {
            val encoded = URLEncoder.encode(query, "UTF-8")
            val urlStr = "https://nominatim.openstreetmap.org/search?q=$encoded&format=json&addressdetails=1&limit=6&countrycodes=ph&viewbox=120.90,14.80,121.15,14.35"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "NomNomFoodJournalApp/1.0")
                connectTimeout = 8000
                readTimeout = 8000
            }

            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val jsonArray = JSONArray(response)

            for (i in 0 until jsonArray.length()) {
                val obj = jsonArray.getJSONObject(i)
                val fullDisplay = obj.getString("display_name")
                val lat = obj.getString("lat").toDouble()
                val lon = obj.getString("lon").toDouble()

                val parts = fullDisplay.split(",").map { it.trim() }
                val conciseName = parts.take(3).joinToString(", ")

                list.add(BranchResult(fullDisplay, conciseName, lat, lon))
            }
        } catch (_: Exception) {
        }
        return list
    }

    private fun resolveAddressFromPoint(point: GeoPoint): String {
        return try {
            @Suppress("DEPRECATION")
            val addresses = Geocoder(this, Locale.getDefault())
                .getFromLocation(point.latitude, point.longitude, 1)
            if (!addresses.isNullOrEmpty()) {
                val addr = addresses[0]
                val street = addr.thoroughfare ?: addr.featureName ?: ""
                val city = addr.locality ?: addr.subAdminArea ?: ""
                listOf(street, city).filter { it.isNotBlank() }.joinToString(", ")
                    .ifEmpty { addr.getAddressLine(0) ?: "%.4f, %.4f".format(point.latitude, point.longitude) }
            } else {
                "%.4f, %.4f".format(point.latitude, point.longitude)
            }
        } catch (_: Exception) {
            "%.4f, %.4f".format(point.latitude, point.longitude)
        }
    }

    private fun compressUriToBase64(uri: Uri): String? {
        return try {
            val inputStream = contentResolver.openInputStream(uri) ?: return null
            val original = BitmapFactory.decodeStream(inputStream)
            inputStream.close()
            if (original == null) return null

            val maxDim = 400
            val scale = minOf(maxDim.toFloat() / original.width, maxDim.toFloat() / original.height, 1f)
            val resized = Bitmap.createScaledBitmap(
                original,
                (original.width * scale).toInt(),
                (original.height * scale).toInt(),
                true
            )

            val outputStream = ByteArrayOutputStream()
            resized.compress(Bitmap.CompressFormat.JPEG, 70, outputStream)
            Base64.encodeToString(outputStream.toByteArray(), Base64.DEFAULT)
        } catch (e: Exception) {
            null
        }
    }

    private fun decodeBase64ToBitmap(base64Str: String): Bitmap? {
        return try {
            val bytes = Base64.decode(base64Str, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
        } catch (e: Exception) {
            null
        }
    }

    private fun saveEntryToFirestore() {
        val uid = auth.currentUser?.uid
        if (uid == null) {
            Toast.makeText(this, "You must be logged in to save entries", Toast.LENGTH_SHORT).show()
            return
        }

        val name = findViewById<EditText>(R.id.dishNameInput).text.toString().trim()
        val date = findViewById<EditText>(R.id.dateInput).text.toString().trim()
        val time = findViewById<EditText>(R.id.timeInput).text.toString().trim()
        val location = findViewById<EditText>(R.id.locationInput).text.toString().trim()
        val rating = findViewById<RatingBar>(R.id.entryRating).rating.toDouble()

        val entryData = hashMapOf<String, Any?>(
            "name" to name,
            "category" to selectedMealCategory,
            "date" to date,
            "time" to time,
            "location" to location,
            "rating" to rating,
            "photoUri" to encodedPhotoBase64
        )

        val entriesRef = db.collection("users").document(uid).collection("entries")

        if (editingEntryId == null) {
            entriesRef.add(entryData)
                .addOnSuccessListener {
                    Toast.makeText(this, "Meal saved!", Toast.LENGTH_SHORT).show()
                    finish()
                }
                .addOnFailureListener { e ->
                    Toast.makeText(this, "Error saving meal: ${e.message}", Toast.LENGTH_LONG).show()
                }
        } else {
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
        val date = findViewById<EditText>(R.id.dateInput)
        val time = findViewById<EditText>(R.id.timeInput)
        val location = findViewById<EditText>(R.id.locationInput)
        val rating = findViewById<RatingBar>(R.id.entryRating)

        if (dishName.text.toString().trim().isEmpty()) {
            dishName.error = "Please enter a dish name"
            dishName.requestFocus()
            return false
        }
        if (selectedMealCategory.isEmpty()) {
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
            location.error = "Please select a location on the map"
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