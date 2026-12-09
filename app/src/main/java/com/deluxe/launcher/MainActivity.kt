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
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.recyclerview.widget.GridLayoutManager
import androidx.recyclerview.widget.RecyclerView
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MainActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs
    private lateinit var allApps: List<AppEntry>
    private lateinit var appsAdapter: AppAdapter
    private lateinit var homeAdapter: AppAdapter
    private lateinit var appsList: RecyclerView
    private lateinit var homeGrid: RecyclerView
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
            onLongClick = { app -> togglePin(app) })
        homeAdapter = AppAdapter(emptyList(), prefs, isHome = true,
            onClick = { app, _ -> launchApp(app) },
            onLongClick = { app -> unpin(app) })
        appsList.adapter = appsAdapter
        homeGrid.adapter = homeAdapter
    }

    private fun applyPrefs() {
        homeGrid.layoutManager = GridLayoutManager(this, prefs.homeColumns.coerceIn(3, 6))
        appsList.layoutManager = GridLayoutManager(this, prefs.columns.coerceIn(3, 7))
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
        val pinnedSet = prefs.pinned
        val pinnedApps = pinnedSet.mapNotNull { pkg -> allApps.find { it.packageName == pkg } }
        homeAdapter.update(pinnedApps)
        homeHint.visibility = if (pinnedApps.isEmpty()) View.VISIBLE else View.GONE
    }

    private fun filterApps(query: String) {
        val q = query.trim().lowercase(Locale.getDefault())
        val filtered = if (q.isEmpty()) allApps else allApps.filter {
            it.label.lowercase(Locale.getDefault()).contains(q)
        }
        appsAdapter.update(filtered)
    }

    private fun togglePin(app: AppEntry) {
        val added = prefs.togglePin(app.packageName)
        refreshHome()
        filterApps(searchBox.text?.toString().orEmpty())
        val msg = if (added) "${app.label} fijado en el inicio" else "${app.label} quitado del inicio"
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
    }

    private fun unpin(app: AppEntry) {
        prefs.removePin(app.packageName)
        refreshHome()
        Toast.makeText(this, "${app.label} quitado del inicio", Toast.LENGTH_SHORT).show()
    }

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
            Toast.makeText(this, "No se pudo abrir ${app.label}", Toast.LENGTH_SHORT).show()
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
        // en el inicio no salimos
    }

}
