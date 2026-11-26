package com.example.nomnom

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView


data class PreferenceItem(
    val title: String,
    val textColorHex: String,
    val bgColorHex: String
)

class PreferencesAdapter(
    private var preferences: List<PreferenceItem>
) : RecyclerView.Adapter<PreferencesAdapter.PrefViewHolder>() {

    class PrefViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val textView: TextView = view.findViewById(R.id.tvPreferenceChip)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): PrefViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_preference_chip, parent, false)
        return PrefViewHolder(view)
    }

    override fun onBindViewHolder(holder: PrefViewHolder, position: Int) {
        val pref = preferences[position]
        holder.textView.text = pref.title

        try {
            val textColor = Color.parseColor(pref.textColorHex)
            holder.textView.setTextColor(textColor)
            
            val bgColor = Color.parseColor(pref.bgColorHex)
            val background = GradientDrawable()
            background.setColor(bgColor)
            background.cornerRadius = 32f // 16dp roughly
            
            holder.textView.background = background
        } catch (e: Exception) {
            // fallback if color parsing fails
        }
    }

    override fun getItemCount() = preferences.size

    fun updatePreferences(newPrefs: List<PreferenceItem>) {
        preferences = newPrefs
        notifyDataSetChanged()
    }
}
