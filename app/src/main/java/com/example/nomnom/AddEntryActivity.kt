package com.example.nomnom

import android.Manifest
import android.app.DatePickerDialog
import android.app.Dialog
import android.app.TimePickerDialog
import android.content.Context
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import android.os.Bundle
import android.util.Base64
import android.view.View
import android.view.Window
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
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
import androidx.core.content.ContextCompat
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.android.material.chip.Chip
import com.google.android.material.chip.ChipGroup
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import org.json.JSONObject
import org.osmdroid.config.Configuration
import org.osmdroid.events.MapEventsReceiver
import org.osmdroid.events.MapListener
import org.osmdroid.events.ScrollEvent
import org.osmdroid.events.ZoomEvent
import org.osmdroid.tileprovider.tilesource.OnlineTileSourceBase
import org.osmdroid.util.GeoPoint
import org.osmdroid.util.MapTileIndex
import org.osmdroid.views.MapView
import org.osmdroid.views.overlay.MapEventsOverlay
import java.io.ByteArrayOutputStream
import java.io.File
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
        val osmdroidConfig = Configuration.getInstance()
        osmdroidConfig.userAgentValue = "NomNomFoodJournalApp/3.0"
        osmdroidConfig.osmdroidTileCache = File(cacheDir, "osmdroid_esri_tiles")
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
        val notesInput = findViewById<EditText>(R.id.entryNotesInput)
        val tagsGroup = findViewById<ChipGroup>(R.id.entryTagsGroup)
        val saveButton = findViewById<Button>(R.id.saveEntryButton)
        val deleteButton = findViewById<Button>(R.id.deleteEntryButton)

        findViewById<ImageView>(R.id.backButton).setOnClickListener { finish() }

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
            notesInput.setText(intent.getStringExtra("ENTRY_NOTES") ?: "")

            val existingCategory = intent.getStringExtra("ENTRY_CATEGORY") ?: ""
            if (existingCategory.isNotEmpty()) {
                selectedMealCategory = existingCategory
                updateCategoryPillUI()
            }

            val existingTags = intent.getStringArrayListExtra("ENTRY_TAGS") ?: arrayListOf()
            for (i in 0 until tagsGroup.childCount) {
                val chip = tagsGroup.getChildAt(i) as? Chip
                if (chip != null && existingTags.contains(chip.text.toString())) {
                    chip.isChecked = true
                }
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
        val osmdroidConfig = Configuration.getInstance()
        osmdroidConfig.userAgentValue = "NomNomFoodJournalApp/3.0"
        osmdroidConfig.osmdroidTileCache = File(cacheDir, "osmdroid_esri_tiles")

        val dialog = Dialog(this)
        dialog.requestWindowFeature(Window.FEATURE_NO_TITLE)
        dialog.setContentView(R.layout.dialog_map_picker)

        val etSearchBranch = dialog.findViewById<EditText>(R.id.etSearchBranch)
        val btnSearchBranch = dialog.findViewById<Button>(R.id.btnSearchBranch)
        val btnNearMe = dialog.findViewById<Button>(R.id.btnNearMe)
        val lvBranchResults = dialog.findViewById<ListView>(R.id.lvBranchResults)
        val mapView = dialog.findViewById<MapView>(R.id.osmMapView)
        val tvSelectedAddress = dialog.findViewById<TextView>(R.id.tvSelectedAddress)
        val btnConfirm = dialog.findViewById<Button>(R.id.btnConfirmLocation)
        val btnCancel = dialog.findViewById<Button>(R.id.btnCancelMap)

        // Esri World Street Map: free, zero API key, crisp full-color street map
        val cleanStreetTileSource = object : OnlineTileSourceBase(
            "EsriWorldStreetMap",
            0,
            19,
            256,
            "",
            arrayOf("https://server.arcgisonline.com/ArcGIS/rest/services/World_Street_Map/MapServer/tile/")
        ) {
            override fun getTileURLString(pMapTileIndex: Long): String {
                val z = MapTileIndex.getZoom(pMapTileIndex)
                val x = MapTileIndex.getX(pMapTileIndex)
                val y = MapTileIndex.getY(pMapTileIndex)
                return "$baseUrl$z/$y/$x"
            }
        }
        mapView.setTileSource(cleanStreetTileSource)
        mapView.setMultiTouchControls(true)

        val defaultPoint = GeoPoint(14.6507, 120.9830)
        mapView.controller.setZoom(16.0)
        mapView.controller.setCenter(defaultPoint)

        var pickedLocationText = ""
        var isProgrammaticMove = false
        val branchResults = mutableListOf<BranchResult>()

        fun updateAddressForPoint(point: GeoPoint) {
            tvSelectedAddress.text = "Finding address..."
            Thread {
                val resolved = resolveAddressFromPoint(point)
                runOnUiThread {
                    pickedLocationText = resolved
                    tvSelectedAddress.text = "📍 $resolved"
                }
            }.start()
        }

        btnNearMe.setOnClickListener {
            val hasFine = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            val hasCoarse = ContextCompat.checkSelfPermission(this, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
            if (hasFine || hasCoarse) {
                val lm = getSystemService(Context.LOCATION_SERVICE) as LocationManager
                val loc = lm.getLastKnownLocation(LocationManager.GPS_PROVIDER)
                    ?: lm.getLastKnownLocation(LocationManager.NETWORK_PROVIDER)
                if (loc != null) {
                    val myPoint = GeoPoint(loc.latitude, loc.longitude)
                    isProgrammaticMove = true
                    mapView.controller.animateTo(myPoint)
                    mapView.controller.setZoom(17.0)
                    updateAddressForPoint(myPoint)
                } else {
                    Toast.makeText(this, "GPS location unavailable on emulator", Toast.LENGTH_SHORT).show()
                }
            } else {
                Toast.makeText(this, "Enable location permission in app settings", Toast.LENGTH_SHORT).show()
            }
        }

        fun performSearch() {
            val query = etSearchBranch.text.toString().trim()
            if (query.isEmpty()) {
                etSearchBranch.error = "Enter a restaurant, mall, or street"
                return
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
                        Toast.makeText(this, "No matches found. Try adding the city (e.g. Caloocan).", Toast.LENGTH_SHORT).show()
                    } else {
                        val labels = branchResults.map { "${it.shortName}\n${it.displayName}" }
                        lvBranchResults.adapter = ArrayAdapter(this, android.R.layout.simple_list_item_1, labels)
                        lvBranchResults.visibility = View.VISIBLE
                    }
                }
            }.start()
        }

        btnSearchBranch.setOnClickListener { performSearch() }
        etSearchBranch.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_SEARCH) {
                performSearch()
                true
            } else false
        }

        lvBranchResults.setOnItemClickListener { _, _, position, _ ->
            val chosen = branchResults[position]
            val point = GeoPoint(chosen.lat, chosen.lon)
            isProgrammaticMove = true
            mapView.controller.animateTo(point)
            mapView.controller.setZoom(17.5)

            pickedLocationText = chosen.shortName
            tvSelectedAddress.text = "📍 ${chosen.shortName}"
            lvBranchResults.visibility = View.GONE
        }

        val receiver = object : MapEventsReceiver {
            override fun singleTapConfirmedHelper(p: GeoPoint): Boolean {
                isProgrammaticMove = true
                mapView.controller.animateTo(p)
                updateAddressForPoint(p)
                return true
            }

            override fun longPressHelper(p: GeoPoint): Boolean = false
        }
        mapView.overlays.add(MapEventsOverlay(receiver))

        mapView.addMapListener(object : MapListener {
            override fun onScroll(event: ScrollEvent?): Boolean {
                if (!isProgrammaticMove) {
                    val center = mapView.mapCenter as GeoPoint
                    pickedLocationText = "%.4f, %.4f".format(center.latitude, center.longitude)
                    tvSelectedAddress.text = "📍 Release or tap to confirm pin..."
                }
                isProgrammaticMove = false
                return true
            }

            override fun onZoom(event: ZoomEvent?): Boolean = true
        })

        btnConfirm.setOnClickListener {
            val center = mapView.mapCenter as GeoPoint
            if (pickedLocationText.isEmpty()) {
                pickedLocationText = resolveAddressFromPoint(center)
            }
            locationInput.setText(pickedLocationText)
            locationInput.error = null
            mapView.onPause()
            dialog.dismiss()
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
            val urlStr = "https://photon.komoot.io/api/?q=$encoded&lat=14.6507&lon=120.9830&limit=8&lang=en"
            val conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("User-Agent", "NomNomFoodJournalApp/3.0")
                connectTimeout = 8000
                readTimeout = 8000
            }

            val response = conn.inputStream.bufferedReader().use { it.readText() }
            val features = JSONObject(response).getJSONArray("features")

            for (i in 0 until features.length()) {
                val feature = features.getJSONObject(i)
                val props = feature.getJSONObject("properties")
                val coords = feature.getJSONObject("geometry").getJSONArray("coordinates")
                val lon = coords.getDouble(0)
                val lat = coords.getDouble(1)

                val name = props.optString("name", "")
                val street = props.optString("street", "")
                val district = props.optString("district", props.optString("suburb", ""))
                val city = props.optString("city", props.optString("county", ""))

                val shortTitle = listOf(name, street, city)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .take(2)
                    .joinToString(", ")
                    .ifEmpty { "%.4f, %.4f".format(lat, lon) }

                val subtitle = listOf(street, district, city)
                    .filter { it.isNotBlank() }
                    .distinct()
                    .joinToString(", ")

                list.add(BranchResult(subtitle, shortTitle, lat, lon))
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
                val place = addr.featureName ?: addr.thoroughfare ?: ""
                val city = addr.locality ?: addr.subAdminArea ?: ""
                listOf(place, city).filter { it.isNotBlank() }.distinct().joinToString(", ")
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
        val notes = findViewById<EditText>(R.id.entryNotesInput).text.toString().trim()

        val tagsGroup = findViewById<ChipGroup>(R.id.entryTagsGroup)
        val selectedTags = mutableListOf<String>()
        for (i in 0 until tagsGroup.childCount) {
            val chip = tagsGroup.getChildAt(i) as? Chip
            if (chip != null && chip.isChecked) {
                selectedTags.add(chip.text.toString())
            }
        }

        val entryData = hashMapOf<String, Any?>(
            "name" to name,
            "category" to selectedMealCategory,
            "date" to date,
            "time" to time,
            "location" to location,
            "rating" to rating,
            "photoUri" to encodedPhotoBase64,
            "notes" to notes,
            "tags" to selectedTags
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