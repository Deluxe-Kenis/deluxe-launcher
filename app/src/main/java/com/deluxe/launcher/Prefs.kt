package com.deluxe.launcher

import android.content.Context

class Prefs(context: Context) {
    private val sp = context.getSharedPreferences("deluxe_prefs", Context.MODE_PRIVATE)
    private val dockCells = 5

    init { migrateIfNeeded() }

    var columns: Int
        get() = sp.getInt("columns", 4)
        set(v) = sp.edit().putInt("columns", v).apply()

    var homeColumns: Int
        get() = sp.getInt("home_columns", 4)
        set(v) { sp.edit().putInt("home_columns", v).apply(); normalizeHome() }

    var homeRows: Int
        get() = sp.getInt("home_rows", 5)
        set(v) { sp.edit().putInt("home_rows", v).apply(); normalizeHome() }

    val homeCellCount: Int get() = homeColumns * homeRows
    val dockCellCount: Int get() = dockCells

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

    // ---- Home slots ("" = celda vacía) ----
    var homeSlots: MutableList<String>
        get() = readSlots("home_slots", homeCellCount)
        set(v) = sp.edit().putString("home_slots", v.joinToString("\n")).apply()

    // ---- Dock slots ("" = celda vacía) ----
    var dockSlots: MutableList<String>
        get() = readSlots("dock_slots", dockCellCount)
        set(v) = sp.edit().putString("dock_slots", v.joinToString("\n")).apply()

    fun isPinned(pkg: String): Boolean = homeSlots.contains(pkg)
    fun isDocked(pkg: String): Boolean = dockSlots.contains(pkg)

    private fun readSlots(key: String, size: Int): MutableList<String> {
        val raw = sp.getString(key, "") ?: ""
        val list = if (raw.isEmpty()) mutableListOf() else raw.split("\n").toMutableList()
        while (list.size < size) list.add("")
        while (list.size > size) {
            val removed = list.removeAt(list.size - 1)
            if (removed.isNotEmpty()) {
                val e = list.indexOf("")
                if (e >= 0) list[e] = removed
            }
        }
        return list
    }

    private fun normalizeHome() {
        // fuerza reajuste del tamaño al cambiar columnas/filas
        homeSlots = homeSlots
    }

    private fun migrateIfNeeded() {
        if (sp.getBoolean("migrated_v2", false)) return
        // migrar antiguo formato de listas (pinned/dock) a celdas
        val oldPinned = (sp.getString("pinned", "") ?: "").split("\n").filter { it.isNotBlank() }
        val oldDock = (sp.getString("dock", "") ?: "").split("\n").filter { it.isNotBlank() }

        if (!sp.contains("home_slots") && oldPinned.isNotEmpty()) {
            val size = homeColumns * homeRows
            val slots = MutableList(size) { "" }
            oldPinned.take(size).forEachIndexed { i, pkg -> slots[i] = pkg }
            sp.edit().putString("home_slots", slots.joinToString("\n")).apply()
        }
        if (!sp.contains("dock_slots") && oldDock.isNotEmpty()) {
            val slots = MutableList(dockCells) { "" }
            oldDock.take(dockCells).forEachIndexed { i, pkg -> slots[i] = pkg }
            sp.edit().putString("dock_slots", slots.joinToString("\n")).apply()
        }
        sp.edit().putBoolean("migrated_v2", true).apply()
    }
}
