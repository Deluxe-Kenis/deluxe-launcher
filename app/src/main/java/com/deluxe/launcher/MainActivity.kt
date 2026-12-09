package com.deluxe.launcher

import android.content.ClipData
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.DragEvent
import android.view.MotionEvent
import android.view.View
import android.view.animation.DecelerateInterpolator
import android.widget.EditText
import android.widget.ImageButton
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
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
    private var isDragging = false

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
            onLongClick = { app, view ->
                startAppDrag(view, app.packageName)
                if (drawerOpen) hideDrawerInstant()
            })
        homeAdapter = AppAdapter(emptyList(), prefs, isHome = true,
            onClick = { app, _ -> launchApp(app) },
            onLongClick = { app, view -> startAppDrag(view, app.packageName) })
        dockAdapter = DockAdapter(emptyList(),
            onClick = { app -> launchApp(app) },
            onLongClick = { app, view -> startAppDrag(view, app.packageName) })

        appsList.adapter = appsAdapter
        homeGrid.adapter = homeAdapter
        dockList.adapter = dockAdapter

        attachDropTarget(homeGrid) { pkg, index -> dropOnHome(pkg, index) }
        attachDropTarget(dockList) { pkg, index -> dropOnDock(pkg, index) }
        attachDropTarget(appsList) { pkg, _ -> dropOnDrawer(pkg) }
        root.setOnDragListener { _, event ->
            if (event.action == DragEvent.ACTION_DRAG_ENDED) isDragging = false
            false
        }
    }

    private fun attachDropTarget(rv: RecyclerView, drop: (String, Int) -> Unit) {
        rv.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DROP -> {
                    val pkg = event.clipData?.getItemAt(0)?.text?.toString()
                    if (pkg != null) {
                        val child = rv.findChildViewUnder(event.x, event.y)
                        val pos = child?.let { rv.getChildAdapterPosition(it) } ?: RecyclerView.NO_POSITION
                        val index = if (pos == RecyclerView.NO_POSITION) (rv.adapter?.itemCount ?: 0) else pos
                        drop(pkg, index)
                    }
                    isDragging = false
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> { isDragging = false; true }
                else -> true
            }
        }
    }

    private fun startAppDrag(view: View, pkg: String) {
        isDragging = true
        val data = ClipData.newPlainText("pkg", pkg)
        view.startDragAndDrop(data, View.DragShadowBuilder(view), pkg, 0)
    }

    private fun hideDrawerInstant() {
        drawerOpen = false
        drawerLayer.visibility = View.GONE
        searchBox.setText("")
        homeLayer.alpha = 1f
        homeLayer.scaleX = 1f
        homeLayer.scaleY = 1f
    }

    private fun dropOnHome(pkg: String, index: Int) {
        val current = homeAdapter.currentItems().map { it.packageName }.toMutableList()
        val from = current.indexOf(pkg)
        if (from >= 0) current.removeAt(from)
        if (prefs.isDocked(pkg)) prefs.removeDock(pkg)
        var target = if (from in 0 until index) index - 1 else index
        target = target.coerceIn(0, current.size)
        current.add(target, pkg)
        prefs.pinned = current
        refreshHome()
    }

    private fun dropOnDock(pkg: String, index: Int) {
        val current = dockAdapter.currentItems().map { it.packageName }.toMutableList()
        val from = current.indexOf(pkg)
        if (from >= 0) current.removeAt(from)
        if (prefs.isPinned(pkg)) prefs.removePin(pkg)
        var target = if (from in 0 until index) index - 1 else index
        target = target.coerceIn(0, current.size)
        current.add(target, pkg)
        prefs.dock = current
        refreshHome()
    }

    private fun dropOnDrawer(pkg: String) {
        prefs.removePin(pkg)
        prefs.removeDock(pkg)
        refreshHome()
        toast("App quitada del inicio y del dock")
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
            if (isDragging) return@setOnTouchListener false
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
