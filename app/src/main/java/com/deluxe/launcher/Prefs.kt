package com.deluxe.launcher

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("deluxe_prefs", Context.MODE_PRIVATE)

    var columns: Int
        get() = sp.getInt("columns", 4)
        set(v) = sp.edit().putInt("columns", v).apply()

    var textSize: Int
        get() = sp.getInt("text_size", 12)
        set(v) = sp.edit().putInt("text_size", v).apply()

    var showSearch: Boolean
        get() = sp.getBoolean("show_search", true)
        set(v) = sp.edit().putBoolean("show_search", v).apply()

    var darkTheme: Boolean
        get() = sp.getBoolean("dark_theme", true)
        set(v) = sp.edit().putBoolean("dark_theme", v).apply()

    var dim: Int
        get() = sp.getInt("dim", 30)
        set(v) = sp.edit().putInt("dim", v).apply()

    var accent: Int
        get() = sp.getInt("accent", 0xFF7C9CFF.toInt())
        set(v) = sp.edit().putInt("accent", v).apply()

    fun getFavorites(): MutableSet<String> =
        sp.getStringSet("favorites", emptySet())?.toMutableSet() ?: mutableSetOf()

    fun toggleFavorite(packageName: String): Boolean {
        val favs = getFavorites()
        val added = if (favs.contains(packageName)) {
            favs.remove(packageName); false
        } else {
            favs.add(packageName); true
        }
        sp.edit().putStringSet("favorites", favs).apply()
        return added
    }

    fun isFavorite(packageName: String): Boolean = getFavorites().contains(packageName)
}
