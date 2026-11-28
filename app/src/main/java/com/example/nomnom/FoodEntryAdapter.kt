package com.example.nomnom

import android.net.Uri
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageButton
import android.widget.ImageView
import android.widget.RatingBar
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class FoodEntryAdapter(
    private var entries: List<FoodEntry>,
    private val onItemClick: (FoodEntry) -> Unit,
    private val onDeleteClick: (FoodEntry) -> Unit
) : RecyclerView.Adapter<FoodEntryAdapter.FoodViewHolder>() {

    class FoodViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val image: ImageView = view.findViewById(R.id.foodImage)
        val name: TextView = view.findViewById(R.id.foodName)
        val category: TextView = view.findViewById(R.id.foodCategory)
        val location: TextView = view.findViewById(R.id.foodLocation)
        val rating: RatingBar = view.findViewById(R.id.foodRating)
        val deleteButton: ImageButton = view.findViewById(R.id.deleteFoodButton)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): FoodViewHolder {
        val view = LayoutInflater.from(parent.context)
            .inflate(R.layout.item_food_entry, parent, false)
        return FoodViewHolder(view)
    }

    override fun onBindViewHolder(holder: FoodViewHolder, position: Int) {
        val entry = entries[position]

        holder.name.text = entry.name
        holder.category.text = entry.category.uppercase()
        holder.location.text = entry.location
        holder.rating.rating = entry.rating

        holder.image.setImageDrawable(null)
        if (!entry.photoUri.isNullOrEmpty()) {
            try {
                holder.image.setImageURI(Uri.parse(entry.photoUri))
            } catch (e: Exception) {
                holder.image.setImageDrawable(null)
            }
        }

        // TAP CARD TO EDIT (UPDATE)
        holder.itemView.setOnClickListener {
            onItemClick(entry)
        }

        // TAP TRASH ICON TO DELETE
        holder.deleteButton.setOnClickListener {
            onDeleteClick(entry)
        }
    }

    override fun getItemCount(): Int = entries.size

    fun updateEntries(newEntries: List<FoodEntry>) {
        entries = newEntries
        notifyDataSetChanged()
    }
}