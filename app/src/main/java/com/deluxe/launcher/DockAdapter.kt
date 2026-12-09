package com.deluxe.launcher

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.ImageView
import androidx.recyclerview.widget.RecyclerView

class DockAdapter(
    private var items: List<AppEntry?>,
    private val prefs: Prefs,
    private val onClick: (AppEntry) -> Unit,
    private val onLongClick: (pos: Int, app: AppEntry, view: View) -> Unit
) : RecyclerView.Adapter<DockAdapter.VH>() {

    private var highlighted = -1

    inner class VH(v: View) : RecyclerView.ViewHolder(v) {
        val icon: ImageView = v.findViewById(R.id.icon)
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): VH {
        val v = LayoutInflater.from(parent.context).inflate(R.layout.item_dock, parent, false)
        return VH(v)
    }

    override fun onBindViewHolder(holder: VH, position: Int) {
        val app = items.getOrNull(position)
        holder.itemView.background = if (position == highlighted) glowBg(holder.itemView) else null
        if (app == null) {
            holder.icon.setImageDrawable(null)
            holder.icon.visibility = View.INVISIBLE
            holder.itemView.setOnClickListener(null)
            holder.itemView.setOnLongClickListener(null)
            holder.itemView.isClickable = false
            holder.itemView.isLongClickable = false
        } else {
            holder.icon.setImageDrawable(app.icon)
            holder.icon.visibility = View.VISIBLE
            holder.itemView.isClickable = true
            holder.itemView.isLongClickable = true
            holder.itemView.setOnClickListener { onClick(app) }
            holder.itemView.setOnLongClickListener {
                onLongClick(position, app, holder.itemView); true
            }
        }
        holder.itemView.alpha = 1f
    }

    override fun getItemCount(): Int = items.size

    fun update(newItems: List<AppEntry?>) {
        items = newItems
        notifyDataSetChanged()
    }

    fun appAt(pos: Int): AppEntry? = items.getOrNull(pos)
    fun isEmpty(pos: Int): Boolean = items.getOrNull(pos) == null

    fun setHighlight(pos: Int) {
        if (pos == highlighted) return
        val old = highlighted
        highlighted = pos
        if (old in 0 until itemCount) notifyItemChanged(old)
        if (pos in 0 until itemCount) notifyItemChanged(pos)
    }

    fun clearHighlight() = setHighlight(-1)

    private fun glowBg(view: View): GradientDrawable {
        val d = view.resources.displayMetrics.density
        return GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = 18 * d
            setColor(Color.argb(60, Color.red(prefs.accent), Color.green(prefs.accent), Color.blue(prefs.accent)))
            setStroke((2 * d).toInt(), prefs.accent)
        }
    }
}
