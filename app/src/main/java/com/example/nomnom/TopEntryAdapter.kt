package com.example.nomnom

import android.graphics.BitmapFactory
import android.util.Base64
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TopEntryAdapter(
    private var entries: List<FoodEntry>,
    private val onItemClick: ((FoodEntry) -> Unit)? = null
) : RecyclerView.Adapter<TopEntryAdapter.TopEntryViewHolder>() {

    class TopEntryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
        val photo: ImageView = view.findViewById(R.id.ivEntryPhoto)
        val title: TextView = view.findViewById(R.id.tvEntryTitle)
        val subtitle: TextView = view.findViewById(R.id.tvEntrySubtitle)
        val rating: TextView = view.findViewById(R.id.tvRating)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): TopEntryViewHolder {
        val view = LayoutInflater.from(parent.context).inflate(R.layout.item_top_entry, parent, false)
        return TopEntryViewHolder(view)
    }

    override fun onBindViewHolder(holder: TopEntryViewHolder, position: Int) {
        val entry = entries[position]
        holder.title.text = entry.name

        val subText = listOf(entry.location, entry.category).filter { it.isNotBlank() }.joinToString(" • ")
        holder.subtitle.text = if (subText.isNotBlank()) subText else "Nomnom Journal"

        holder.rating.text = "%.1f".format(entry.rating)

        if (!entry.photoUri.isNullOrEmpty()) {
            try {
                val bytes = Base64.decode(entry.photoUri, Base64.DEFAULT)
                val bitmap = BitmapFactory.decodeByteArray(bytes, 0, bytes.size)
                if (bitmap != null) {
                    holder.photo.setImageBitmap(bitmap)
                } else {
                    holder.photo.setImageResource(android.R.drawable.ic_menu_gallery)
                }
            } catch (_: Exception) {
                holder.photo.setImageResource(android.R.drawable.ic_menu_gallery)
            }
        } else {
            holder.photo.setImageResource(android.R.drawable.ic_menu_gallery)
        }

        holder.itemView.setOnClickListener {
            onItemClick?.invoke(entry)
        }
    }

    override fun getItemCount() = entries.size

    fun updateEntries(newEntries: List<FoodEntry>) {
        entries = newEntries
        notifyDataSetChanged()
    }
}
