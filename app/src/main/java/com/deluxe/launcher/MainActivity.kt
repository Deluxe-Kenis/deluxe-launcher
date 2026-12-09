package com.deluxe.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.ItemTouchHelper
import androidx.recyclerview.widget.LinearLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var allApps: List<AppEntry>
    private lateinit var appsAdapter: AppAdapter
    private lateinit var homeAdapter: AppAdapter
    private lateinit var dockAdapter: DockAdapter
    private lateinit var appsList: RecyclerView
    private lateinit var homeGrid: RecyclerView
    private lateinit var dockList: RecyclerView
    private lateinit var searchBox: EditText
    private lateinit var root: android.widget.FrameLayout
    private lateinit var homeLayer: View
    private lateinit var drawerLayer: View
    private lateinit var homeHint: TextView

    private var drawerOpen = false
    private var touchStartY = 0f

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        root = findViewById(R.id.root)
        homeLayer = findViewById(R.id.homeLayer)
        drawerLayer = findViewById(R.id.drawerLayer)
        searchBox = findViewById(R.id.searchBox)
        appsList = findViewById(R.id.appsList)
        homeGrid = findViewById(R.id.homeGrid)
        dockList = findViewById(R.id.dockList)
        homeHint = findViewById(R.id.homeHint)

        findViewById<TextView>(R.id.dateText).text =
            SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())

        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        findViewById<ImageButton>(R.id.btnDrawer).setOnClickListener { openDrawer() }

        setupLists()
        loadApps()
        applyPrefs()
        setupGestures()

        searchBox.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) {}
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) {
                filterApps(s?.toString().orEmpty())
            }
            override fun afterTextChanged(s: Editable?) {}
        })
    }

    override fun onResume() {
        super.onResume()
        if (::prefs.isInitialized) {
            applyPrefs()
            if (::allApps.isInitialized) {
                refreshHome()
                filterApps(searchBox.text?.toString().orEmpty())
            }
        }
        if (prefs.animations) {
            homeLayer.scaleX = 0.94f
            homeLayer.scaleY = 0.94f
            homeLayer.alpha = 0f
            homeLayer.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setDuration(220).setInterpolator(DecelerateInterpolator()).start()
        }
    }

    private fun setupLists() {
        appsAdapter = AppAdapter(emptyList(), prefs, isHome = false,
            onClick = { app, _ -> launchApp(app) },
            onLongClick = { app, _ -> showDrawerMenu(app) })
        homeAdapter = AppAdapter(emptyList(), prefs, isHome = true,
            onClick = { app, _ -> launchApp(app) },
            onLongClick = { app, _ -> showHomeMenu(app) })
        dockAdapter = DockAdapter(emptyList(),
            onClick = { app -> launchApp(app) },
            onLongClick = { app -> showDockMenu(app) })

        appsList.adapter = appsAdapter
        homeGrid.adapter = homeAdapter
        dockList.adapter = dockAdapter

        attachDragHome()
        attachDragDock()
    }

    private fun attachDragHome() {
        val cb = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.UP or ItemTouchHelper.DOWN or ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT,
            0
        ) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                homeAdapter.onItemMove(vh.bindingAdapterPosition, target.bindingAdapterPosition)
                return true
            }
            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {}
            override fun isLongPressDragEnabled(): Boolean = true
            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(rv, vh)
                homeAdapter.draggedPos = -1
                prefs.pinned = homeAdapter.currentItems().map { it.packageName }.toMutableList()
            }
            override fun onSelectedChanged(vh: RecyclerView.ViewHolder?, actionState: Int) {
                super.onSelectedChanged(vh, actionState)
                if (actionState == ItemTouchHelper.ACTION_STATE_DRAG && vh != null) {
                    homeAdapter.draggedPos = vh.bindingAdapterPosition
                    vh.itemView.animate().scaleX(1.12f).scaleY(1.12f).alpha(0.85f).setDuration(120).start()
                }
            }
        }
        ItemTouchHelper(cb).attachToRecyclerView(homeGrid)
    }

    private fun attachDragDock() {
        val cb = object : ItemTouchHelper.SimpleCallback(
            ItemTouchHelper.LEFT or ItemTouchHelper.RIGHT, 0
        ) {
            override fun onMove(rv: RecyclerView, vh: RecyclerView.ViewHolder, target: RecyclerView.ViewHolder): Boolean {
                dockAdapter.onItemMove(vh.bindingAdapterPosition, target.bindingAdapterPosition)
                return true
            }
            override fun onSwiped(vh: RecyclerView.ViewHolder, dir: Int) {}
            override fun isLongPressDragEnabled(): Boolean = true
            override fun clearView(rv: RecyclerView, vh: RecyclerView.ViewHolder) {
                super.clearView(rv, vh)
                prefs.dock = dockAdapter.currentItems().map { it.packageName }.toMutableList()
            }
        }
        ItemTouchHelper(cb).attachToRecyclerView(dockList)
    }

    private fun applyPrefs() {
        homeGrid.layoutManager = GridLayoutManager(this, prefs.homeColumns.coerceIn(3, 6))
        appsList.layoutManager = GridLayoutManager(this, prefs.columns.coerceIn(3, 7))
        dockList.layoutManager = LinearLayoutManager(this, LinearLayoutManager.HORIZONTAL, false)
        searchBox.visibility = if (prefs.showSearch) View.VISIBLE else View.GONE

        val alpha = (prefs.dim.coerceIn(0, 80) * 255 / 100)
        root.setBackgroundColor(Color.argb(alpha, 0, 0, 0))

        val accent = prefs.accent
        homeHint.setTextColor(Color.argb(136, Color.red(accent), Color.green(accent), Color.blue(accent)))

        if (::allApps.isInitialized) {
            refreshHome()
            filterApps(searchBox.text?.toString().orEmpty())
        }
    }

    private fun setupGestures() {
        root.setOnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> { touchStartY = event.y; false }
                MotionEvent.ACTION_UP -> {
                    val dy = event.y - touchStartY
                    if (!drawerOpen && dy < -120) openDrawer()
                    else if (drawerOpen && dy > 120) closeDrawer()
                    false
                }
                else -> false
            }
        }
    }

    private fun loadApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).addCategory(Intent.CATEGORY_LAUNCHER)
        val resolved = pm.queryIntentActivities(intent, PackageManager.MATCH_ALL)
        allApps = resolved
            .map {
                AppEntry(
                    label = it.loadLabel(pm).toString(),
                    packageName = it.activityInfo.packageName,
                    icon = it.loadIcon(pm)
                )
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }

        appsAdapter.update(allApps)
        refreshHome()
    }

    private fun refreshHome() {
        val pinnedApps = prefs.pinned.mapNotNull { pkg -> allApps.find { it.packageName == pkg } }
        homeAdapter.update(pinnedApps)
        homeHint.visibility = if (pinnedApps.isEmpty()) View.VISIBLE else View.GONE

        val dockApps = prefs.dock.mapNotNull { pkg -> allApps.find { it.packageName == pkg } }
        dockAdapter.update(dockApps)
        dockList.visibility = if (dockApps.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun filterApps(query: String) {
        val q = query.trim().lowercase(Locale.getDefault())
        val filtered = if (q.isEmpty()) allApps else allApps.filter {
            it.label.lowercase(Locale.getDefault()).contains(q)
        }
        appsAdapter.update(filtered)
    }

    private fun findApp(pkg: String): AppEntry? = allApps.find { it.packageName == pkg }

    private fun showDrawerMenu(app: AppEntry) {
        val pinned = prefs.isPinned(app.packageName)
        val docked = prefs.isDocked(app.packageName)
        val options = arrayListOf<String>()
        options.add(if (pinned) "Quitar del inicio" else "Fijar en el inicio")
        options.add(if (docked) "Quitar del dock" else "Añadir al dock")
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(options.toTypedArray()) { _, which ->
                when (which) {
                    0 -> {
                        val added = prefs.togglePin(app.packageName)
                        refreshHome()
                        filterApps(searchBox.text?.toString().orEmpty())
                        toast(if (added) "${app.label} fijado en el inicio" else "${app.label} quitado del inicio")
                    }
                    1 -> {
                        val added = prefs.toggleDock(app.packageName)
                        refreshHome()
                        toast(if (added) "${app.label} añadido al dock" else "${app.label} quitado del dock")
                    }
                }
            }
            .show()
    }

    private fun showHomeMenu(app: AppEntry) {
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(arrayOf("Quitar del inicio", "Añadir al dock")) { _, which ->
                when (which) {
                    0 -> { prefs.removePin(app.packageName); refreshHome(); toast("${app.label} quitado del inicio") }
                    1 -> { prefs.toggleDock(app.packageName); refreshHome(); toast("${app.label} en el dock") }
                }
            }
            .show()
    }

    private fun showDockMenu(app: AppEntry) {
        AlertDialog.Builder(this)
            .setTitle(app.label)
            .setItems(arrayOf("Quitar del dock", "Fijar en el inicio")) { _, which ->
                when (which) {
                    0 -> { prefs.removeDock(app.packageName); refreshHome(); toast("${app.label} quitado del dock") }
                    1 -> { prefs.togglePin(app.packageName); refreshHome(); toast("${app.label} en el inicio") }
                }
            }
            .show()
    }

    private fun toast(msg: String) = Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()

    private fun openDrawer() {
        if (drawerOpen) return
        drawerOpen = true
        drawerLayer.visibility = View.VISIBLE
        drawerLayer.translationY = drawerLayer.height.toFloat().takeIf { it > 0 } ?: 2000f
        drawerLayer.alpha = 0.85f
        val dur = if (prefs.animations) 260L else 0L
        drawerLayer.animate().translationY(0f).alpha(1f).setDuration(dur)
            .setInterpolator(DecelerateInterpolator()).start()
        if (prefs.animations) {
            homeLayer.animate().scaleX(0.9f).scaleY(0.9f).alpha(0f)
                .setDuration(dur).setInterpolator(DecelerateInterpolator()).start()
        } else {
            homeLayer.alpha = 0f
        }
    }

    private fun closeDrawer() {
        if (!drawerOpen) return
        drawerOpen = false
        val dur = if (prefs.animations) 220L else 0L
        drawerLayer.animate().translationY(drawerLayer.height.toFloat()).alpha(0.85f)
            .setDuration(dur).setInterpolator(DecelerateInterpolator())
            .withEndAction {
                drawerLayer.visibility = View.GONE
                searchBox.setText("")
            }.start()
        homeLayer.animate().scaleX(1f).scaleY(1f).alpha(1f)
            .setDuration(dur).setInterpolator(DecelerateInterpolator()).start()
    }

    private fun launchApp(app: AppEntry) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent == null) {
            toast("No se pudo abrir ${app.label}")
            return
        }
        if (drawerOpen) closeDrawer()
        if (prefs.animations) {
            homeLayer.animate().scaleX(0.85f).scaleY(0.85f).alpha(0f)
                .setDuration(160).start()
            overridePendingTransition(R.anim.app_open_enter, R.anim.app_open_exit)
        }
        startActivity(intent)
    }

    override fun onBackPressed() {
        if (drawerOpen) {
            closeDrawer()
        } else if (searchBox.text.isNotEmpty()) {
            searchBox.setText("")
        }
    }
}
