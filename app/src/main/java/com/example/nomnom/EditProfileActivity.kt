package com.example.nomnom

import android.app.DatePickerDialog
import android.os.Bundle
import android.text.InputType
import android.view.MotionEvent
import android.widget.EditText
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat
import com.google.firebase.auth.EmailAuthProvider
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import java.util.Calendar

class EditProfileActivity : AppCompatActivity() {

    private lateinit var auth: FirebaseAuth
    private lateinit var db: FirebaseFirestore
    
    private val photoPicker = registerForActivityResult(
        ActivityResultContracts.GetContent()
    ) { uri ->
        if (uri != null) {
            val ivProfilePic = findViewById<ImageView>(R.id.ivProfilePic)
            ivProfilePic.setImageURI(uri)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_edit_profile)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        auth = FirebaseAuth.getInstance()
        db = FirebaseFirestore.getInstance()

        val btnBack = findViewById<ImageView>(R.id.btnBack)
        val btnCancel = findViewById<TextView>(R.id.btnCancel)
        val btnSaveChanges = findViewById<LinearLayout>(R.id.btnSaveChanges)

        val etUsername = findViewById<EditText>(R.id.etUsername)
        val etBio = findViewById<EditText>(R.id.etBio)
        val etEmail = findViewById<EditText>(R.id.etEmail)
        val etPhone = findViewById<EditText>(R.id.etPhone)
        val etDob = findViewById<EditText>(R.id.etDob)
        val etCurrentPassword = findViewById<EditText>(R.id.etCurrentPassword)
        val etNewPassword = findViewById<EditText>(R.id.etNewPassword)
        val etConfirmNewPassword = findViewById<EditText>(R.id.etConfirmNewPassword)
        
        val tvChangePhoto = findViewById<TextView>(R.id.tvChangePhoto)

        val user = auth.currentUser
        if (user != null) {
            etEmail.setText(user.email)
            
            db.collection("users").document(user.uid)
                .get()
                .addOnSuccessListener { document ->
                    if (document != null && document.exists()) {
                        etUsername.setText(document.getString("username"))
                        etBio.setText(document.getString("bio"))
                        etPhone.setText(document.getString("phone"))
                        etDob.setText(document.getString("dob"))
                    }
                }
        }

        etDob.setOnClickListener {
            val calendar = Calendar.getInstance()
            val year = calendar.get(Calendar.YEAR)
            val month = calendar.get(Calendar.MONTH)
            val day = calendar.get(Calendar.DAY_OF_MONTH)

            val datePickerDialog = DatePickerDialog(
                this,
                { _, selectedYear, selectedMonth, selectedDay ->
                    etDob.setText("%02d / %02d / %04d".format(selectedDay, selectedMonth + 1, selectedYear))
                },
                year,
                month,
                day
            )
            // Prevent future dates
            datePickerDialog.datePicker.maxDate = System.currentTimeMillis()
            datePickerDialog.show()
        }

        btnBack.setOnClickListener { finish() }
        btnCancel.setOnClickListener { finish() }
        
        tvChangePhoto.setOnClickListener {
            photoPicker.launch("image/*")
        }

        etCurrentPassword.setupPasswordVisibilityToggle()
        etNewPassword.setupPasswordVisibilityToggle()
        etConfirmNewPassword.setupPasswordVisibilityToggle()

        btnSaveChanges.setOnClickListener {
            if (user != null) {
                val newUsername = etUsername.text.toString().trim()
                val newBio = etBio.text.toString().trim()
                val newPhone = etPhone.text.toString().trim()
                val newDob = etDob.text.toString().trim()

                if (newUsername.isEmpty()) {
                    Toast.makeText(this, "Username cannot be empty", Toast.LENGTH_SHORT).show()
                    return@setOnClickListener
                }

                val userUpdates = hashMapOf<String, Any>(
                    "username" to newUsername,
                    "bio" to newBio,
                    "phone" to newPhone,
                    "dob" to newDob
                )

                db.collection("users").document(user.uid)
                    .set(userUpdates, com.google.firebase.firestore.SetOptions.merge())
                    .addOnSuccessListener {
                        val currentPass = etCurrentPassword.text.toString()
                        val newPass = etNewPassword.text.toString()
                        val confirmPass = etConfirmNewPassword.text.toString()

                        if (newPass.isNotEmpty()) {
                            if (currentPass.isEmpty()) {
                                Toast.makeText(this, "Please enter your current password to update it.", Toast.LENGTH_SHORT).show()
                                return@addOnSuccessListener
                            }
                            
                            if (newPass == currentPass) {
                                Toast.makeText(this, "New password cannot be the same as your current password.", Toast.LENGTH_SHORT).show()
                                return@addOnSuccessListener
                            }

                            if (newPass == confirmPass) {
                                val credential = EmailAuthProvider.getCredential(user.email!!, currentPass)
                                user.reauthenticate(credential).addOnCompleteListener { reauthTask ->
                                    if (reauthTask.isSuccessful) {
                                        user.updatePassword(newPass).addOnCompleteListener { task ->
                                            if(task.isSuccessful) {
                                                Toast.makeText(this, "Profile & Password updated!", Toast.LENGTH_SHORT).show()
                                                finish()
                                            } else {
                                                 Toast.makeText(this, "Failed to update password: ${task.exception?.message}", Toast.LENGTH_LONG).show()
                                            }
                                        }
                                    } else {
                                        Toast.makeText(this, "Authentication failed. Incorrect current password.", Toast.LENGTH_LONG).show()
                                    }
                                }
                            } else {
                                Toast.makeText(this, "New passwords do not match", Toast.LENGTH_SHORT).show()
                            }
                        } else {
                            Toast.makeText(this, "Profile updated!", Toast.LENGTH_SHORT).show()
                            finish()
                        }
                    }
                    .addOnFailureListener { e ->
                        Toast.makeText(this, "Error saving profile: ${e.message}", Toast.LENGTH_SHORT).show()
                    }
            }
        }
    }
}
