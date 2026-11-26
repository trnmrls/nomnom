package com.example.nomnom

import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class TopEntryAdapter(
    private var entries: List<FoodEntry>
) : RecyclerView.Adapter<TopEntryAdapter.TopEntryViewHolder>() {

    class TopEntryViewHolder(view: View) : RecyclerView.ViewHolder(view) {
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
        holder.subtitle.text = "${entry.location} • ${entry.category}"
        holder.rating.text = entry.rating.toString()
    }

    override fun getItemCount() = entries.size

    fun updateEntries(newEntries: List<FoodEntry>) {
        entries = newEntries
        notifyDataSetChanged()
    }
}
