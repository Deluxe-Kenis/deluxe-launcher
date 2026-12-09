package com.deluxe.launcher

import android.graphics.Color
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import android.widget.TextView
import androidx.recyclerview.widget.RecyclerView

class AppAdapter(
    private var items: List<AppEntry>,
    private val prefs: Prefs,
    private val isHome: Boolean,
    private val onClick: (AppEntry, View) -> Unit,
    private val onLongClick: (AppEntry, View) -> Unit
) : RecyclerView.Adapter<AppAdapter.VH>() {

    class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
        val label: TextView = v.findViewById(R.id.label)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_app, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val item = items[position]
        holder.icon.setImageDrawable(item.icon)
        holder.label.text = item.label
        holder.label.textSize = prefs.textSize.toFloat()
        holder.label.visibility = if (prefs.showAppNames) View.VISIBLE else View.GONE
        val pinned = prefs.isPinned(item.packageName)
        holder.label.setTextColor(if (isHome || pinned) prefs.accent else Color.WHITE)
        holder.itemView.alpha = 1f
        holder.itemView.scaleX = if (position == draggedPos) 1.12f else 1f
        holder.itemView.scaleY = if (position == draggedPos) 1.12f else 1f
        holder.itemView.setOnClickListener { onClick(item, holder.icon) }
        holder.itemView.setOnLongClickListener { onLongClick(item, holder.itemView); true }
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<AppEntry>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun itemAt(pos: Int): AppEntry? = items.getOrNull(pos)

    fun currentItems(): List<AppEntry> = items

    var draggedPos = -1

    fun onItemMove(from: Int, to: Int) {
        val list = items.toMutableList()
        if (from in list.indices && to in list.indices) {
            val item = list.removeAt(from)
            list.add(to, item)
            items = list
            notifyItemMoved(from, to)
        }
    }
}
