package com.example.nomnom

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.MotionEvent
import android.widget.CheckBox
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

class ResetPasswordActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContentView(R.layout.activity_reset_password)

        ViewCompat.setOnApplyWindowInsetsListener(findViewById(android.R.id.content)) { v, insets ->
            val systemBars = insets.getInsets(WindowInsetsCompat.Type.systemBars())
            v.setPadding(systemBars.left, systemBars.top, systemBars.right, systemBars.bottom)
            insets
        }

        val btnBack = findViewById<android.widget.ImageView>(R.id.btnBack)
        val etPassword = findViewById<EditText>(R.id.etPassword)
        val etConfirmPassword = findViewById<EditText>(R.id.etConfirmPassword)
        val btnResetPassword = findViewById<LinearLayout>(R.id.btnResetPassword)

        val cbLength = findViewById<CheckBox>(R.id.cbLength)
        val cbLowercase = findViewById<CheckBox>(R.id.cbLowercase)
        val cbUppercase = findViewById<CheckBox>(R.id.cbUppercase)
        val cbNumber = findViewById<CheckBox>(R.id.cbNumber)
        val cbSymbol = findViewById<CheckBox>(R.id.cbSymbol)

        btnBack.setOnClickListener {
            finish()
        }

        etPassword.setupPasswordVisibilityToggle()
        etConfirmPassword.setupPasswordVisibilityToggle()

        etPassword.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {}
            override fun afterTextChanged(s: Editable?) {
                val p = s.toString()
                cbLength.isChecked = p.length >= 8
                cbLowercase.isChecked = p.any { it.isLowerCase() }
                cbUppercase.isChecked = p.any { it.isUpperCase() }
                cbNumber.isChecked = p.any { it.isDigit() }
                cbSymbol.isChecked = p.any { !it.isLetterOrDigit() }
            }
        })

        btnResetPassword.setOnClickListener {
            val password = etPassword.text.toString()
            val confirmPassword = etConfirmPassword.text.toString()

            if (password.isEmpty() || confirmPassword.isEmpty()) {
                Toast.makeText(this, "Please fill in all fields", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (password != confirmPassword) {
                Toast.makeText(this, "Passwords do not match", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            if (!cbLength.isChecked || !cbLowercase.isChecked || !cbUppercase.isChecked || !cbNumber.isChecked || !cbSymbol.isChecked) {
                Toast.makeText(this, "Please meet all password requirements", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }

            // Here you would integrate with Firebase Auth to confirm password reset
            // e.g. auth.confirmPasswordReset(code, password).addOnCompleteListener { ... }
            Toast.makeText(this, "Password reset successfully (Mock)", Toast.LENGTH_SHORT).show()
            finish()
        }
    }
}
