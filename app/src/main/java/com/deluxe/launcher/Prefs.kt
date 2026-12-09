package com.deluxe.launcher

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("deluxe_prefs", Context.MODE_PRIVATE)

    var columns: Int
        get() = sp.getInt("columns", 4)
        set(v) = sp.edit().putInt("columns", v).apply()

    var homeColumns: Int
        get() = sp.getInt("home_columns", 4)
        set(v) = sp.edit().putInt("home_columns", v).apply()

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

    var showAppNames: Boolean
        get() = sp.getBoolean("show_app_names", true)
        set(v) = sp.edit().putBoolean("show_app_names", v).apply()

    var animations: Boolean
        get() = sp.getBoolean("animations", true)
        set(v) = sp.edit().putBoolean("animations", v).apply()

    var pinned: MutableList<String>
        get() = (sp.getString("pinned", "") ?: "")
            .split("\n").filter { it.isNotBlank() }.toMutableList()
        set(v) = sp.edit().putString("pinned", v.joinToString("\n")).apply()

    fun isPinned(pkg: String): Boolean = pinned.contains(pkg)

    fun togglePin(pkg: String): Boolean {
        val list = pinned
        val added = if (list.contains(pkg)) {
            list.remove(pkg); false
        } else {
            list.add(pkg); true
        }
        pinned = list
        return added
    }

    fun removePin(pkg: String) {
        val list = pinned
        if (list.remove(pkg)) pinned = list
    }

    var dock: MutableList<String>
        get() = (sp.getString("dock", "") ?: "")
            .split("\n").filter { it.isNotBlank() }.toMutableList()
        set(v) = sp.edit().putString("dock", v.joinToString("\n")).apply()

    fun isDocked(pkg: String): Boolean = dock.contains(pkg)

    fun toggleDock(pkg: String): Boolean {
        val list = dock
        val added = if (list.contains(pkg)) {
            list.remove(pkg); false
        } else {
            list.add(pkg); true
        }
        dock = list
        return added
    }

    fun removeDock(pkg: String) {
        val list = dock
        if (list.remove(pkg)) dock = list
    }

    fun movePinned(from: Int, to: Int) {
        val list = pinned
        if (from in list.indices && to in list.indices) {
            val item = list.removeAt(from)
            list.add(to, item)
            pinned = list
        }
    }

    fun moveDock(from: Int, to: Int) {
        val list = dock
        if (from in list.indices && to in list.indices) {
            val item = list.removeAt(from)
            list.add(to, item)
            dock = list
        }
    }
}
