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
    private lateinit var homeAdapter: HomeAdapter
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

    private val SRC_DRAWER = 0
    private val SRC_HOME = 1
    private val SRC_DOCK = 2

    private val TGT_HOME = 1
    private val TGT_DOCK = 2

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
        appsAdapter = AppAdapter(emptyList(), prefs,
            onClick = { app, _ -> launchApp(app) },
            onLongClick = { app, view ->
                startAppDrag(view, app.packageName, SRC_DRAWER, -1)
                hideDrawerInstant()
            })
        homeAdapter = HomeAdapter(emptyList(), prefs,
            onClick = { app -> launchApp(app) },
            onLongClick = { pos, app, view -> startAppDrag(view, app.packageName, SRC_HOME, pos) })
        dockAdapter = DockAdapter(emptyList(), prefs,
            onClick = { app -> launchApp(app) },
            onLongClick = { pos, app, view -> startAppDrag(view, app.packageName, SRC_DOCK, pos) })

        appsList.adapter = appsAdapter
        homeGrid.adapter = homeAdapter
        dockList.adapter = dockAdapter

        attachHomeDrop()
        attachDockDrop()
        attachDrawerDrop()
        root.setOnDragListener { _, event ->
            if (event.action == DragEvent.ACTION_DRAG_ENDED) {
                isDragging = false
                homeAdapter.clearHighlight()
                dockAdapter.clearHighlight()
            }
            false
        }
    }

    private fun attachHomeDrop() {
        homeGrid.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DRAG_ENTERED, DragEvent.ACTION_DRAG_LOCATION -> {
                    val pos = childPosAt(homeGrid, event.x, event.y)
                    homeAdapter.setHighlight(pos)
                    dockAdapter.clearHighlight()
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> { homeAdapter.clearHighlight(); true }
                DragEvent.ACTION_DROP -> {
                    val pos = childPosAt(homeGrid, event.x, event.y)
                    if (pos >= 0) handleDrop(event, TGT_HOME, pos)
                    homeAdapter.clearHighlight()
                    dockAdapter.clearHighlight()
                    isDragging = false
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    homeAdapter.clearHighlight(); dockAdapter.clearHighlight(); isDragging = false; true
                }
                else -> true
            }
        }
    }

    private fun attachDockDrop() {
        dockList.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DRAG_ENTERED, DragEvent.ACTION_DRAG_LOCATION -> {
                    val pos = childPosAt(dockList, event.x, event.y)
                    dockAdapter.setHighlight(pos)
                    homeAdapter.clearHighlight()
                    true
                }
                DragEvent.ACTION_DRAG_EXITED -> { dockAdapter.clearHighlight(); true }
                DragEvent.ACTION_DROP -> {
                    val pos = childPosAt(dockList, event.x, event.y)
                    if (pos >= 0) handleDrop(event, TGT_DOCK, pos)
                    homeAdapter.clearHighlight()
                    dockAdapter.clearHighlight()
                    isDragging = false
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> {
                    homeAdapter.clearHighlight(); dockAdapter.clearHighlight(); isDragging = false; true
                }
                else -> true
            }
        }
    }

    private fun attachDrawerDrop() {
        appsList.setOnDragListener { _, event ->
            when (event.action) {
                DragEvent.ACTION_DRAG_STARTED -> true
                DragEvent.ACTION_DROP -> {
                    val pkg = event.clipData?.getItemAt(0)?.text?.toString()
                    if (pkg != null) dropOnDrawer(pkg)
                    isDragging = false
                    true
                }
                DragEvent.ACTION_DRAG_ENDED -> { isDragging = false; true }
                else -> true
            }
        }
    }

    private fun childPosAt(rv: RecyclerView, x: Float, y: Float): Int {
        val child = rv.findChildViewUnder(x, y) ?: return -1
        return rv.getChildAdapterPosition(child)
    }

    private fun handleDrop(event: DragEvent, targetList: Int, targetIndex: Int) {
        val pkg = event.clipData?.getItemAt(0)?.text?.toString() ?: return
        val src = (event.localState as? String) ?: ""
        val parts = src.split(":")
        val srcType = parts.getOrNull(0)?.toIntOrNull() ?: SRC_DRAWER
        val srcIndex = parts.getOrNull(1)?.toIntOrNull() ?: -1
        relocate(pkg, srcType, srcIndex, targetList, targetIndex)
    }

    private fun relocate(pkg: String, srcType: Int, srcIndex: Int, targetList: Int, targetIndex: Int) {
        val home = prefs.homeSlots
        val dock = prefs.dockSlots
        val targetRef = if (targetList == TGT_HOME) home else dock
        if (targetIndex !in targetRef.indices) return

        val occupant = targetRef[targetIndex].ifBlank { null }
        if (occupant == pkg) return

        // quitar pkg de donde esté
        home.forEachIndexed { i, v -> if (v == pkg) home[i] = "" }
        dock.forEachIndexed { i, v -> if (v == pkg) dock[i] = "" }

        if (occupant != null) {
            val placed = when {
                srcType == SRC_HOME && srcIndex in home.indices && home[srcIndex].isEmpty() -> {
                    home[srcIndex] = occupant; true
                }
                srcType == SRC_DOCK && srcIndex in dock.indices && dock[srcIndex].isEmpty() -> {
                    dock[srcIndex] = occupant; true
                }
                else -> {
                    val emptyIdx = targetRef.indexOfFirst { it.isEmpty() }
                    if (emptyIdx >= 0) { targetRef[emptyIdx] = occupant; true } else false
                }
            }
            if (!placed) {
                // no hay espacio: deshacer
                targetRef[targetIndex] = occupant
                restoreSource(pkg, srcType, srcIndex, home, dock)
                prefs.homeSlots = home
                prefs.dockSlots = dock
                refreshHome()
                toast("No hay espacio en esa zona")
                return
            }
        }

        targetRef[targetIndex] = pkg
        prefs.homeSlots = home
        prefs.dockSlots = dock
        refreshHome()
    }

    private fun restoreSource(pkg: String, srcType: Int, srcIndex: Int, home: MutableList<String>, dock: MutableList<String>) {
        when {
            srcType == SRC_HOME && srcIndex in home.indices -> home[srcIndex] = pkg
            srcType == SRC_DOCK && srcIndex in dock.indices -> dock[srcIndex] = pkg
        }
    }

    private fun dropOnDrawer(pkg: String) {
        val home = prefs.homeSlots
        val dock = prefs.dockSlots
        var changed = false
        home.forEachIndexed { i, v -> if (v == pkg) { home[i] = ""; changed = true } }
        dock.forEachIndexed { i, v -> if (v == pkg) { dock[i] = ""; changed = true } }
        prefs.homeSlots = home
        prefs.dockSlots = dock
        refreshHome()
        if (changed) toast("App quitada del inicio y del dock")
    }

    private fun startAppDrag(view: View, pkg: String, srcType: Int, srcIndex: Int) {
        isDragging = true
        val data = ClipData.newPlainText("pkg", pkg)
        view.startDragAndDrop(data, View.DragShadowBuilder(view), "$srcType:$srcIndex", 0)
    }

    private fun hideDrawerInstant() {
        drawerOpen = false
        drawerLayer.visibility = View.GONE
        searchBox.setText("")
        homeLayer.alpha = 1f
        homeLayer.scaleX = 1f
        homeLayer.scaleY = 1f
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
        val homeSlots = prefs.homeSlots
        val homeItems: List<AppEntry?> = homeSlots.map { pkg ->
            if (pkg.isBlank()) null else allApps.find { it.packageName == pkg }
        }
        homeAdapter.update(homeItems)
        val anyHome = homeItems.any { it != null }
        homeHint.visibility = if (anyHome) View.GONE else View.VISIBLE

        val dockSlots = prefs.dockSlots
        val dockItems: List<AppEntry?> = dockSlots.map { pkg ->
            if (pkg.isBlank()) null else allApps.find { it.packageName == pkg }
        }
        dockAdapter.update(dockItems)
        dockList.visibility = View.VISIBLE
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
