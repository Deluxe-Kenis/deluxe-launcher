package com.deluxe.launcher

import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.View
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
    private lateinit var favAdapter: AppAdapter
    private lateinit var appsList: RecyclerView
    private lateinit var favList: RecyclerView
    private lateinit var searchBox: EditText
    private lateinit var favLabel: TextView
    private lateinit var root: LinearLayout

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_main)
        prefs = Prefs(this)

        root = findViewById(R.id.root)
        searchBox = findViewById(R.id.searchBox)
        appsList = findViewById(R.id.appsList)
        favList = findViewById(R.id.favoritesList)
        favLabel = findViewById(R.id.favoritesLabel)

        findViewById<TextView>(R.id.dateText).text =
            SimpleDateFormat("EEEE, d MMMM", Locale.getDefault()).format(Date())

        findViewById<ImageButton>(R.id.btnSettings).setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }

        setupLists()
        loadApps()
        applyPrefs()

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
            if (::allApps.isInitialized) refreshFavorites()
        }
    }

    private fun setupLists() {
        val onClick: (AppEntry) -> Unit = { launchApp(it) }
        val onLong: (AppEntry) -> Unit = { toggleFav(it) }
        appsAdapter = AppAdapter(emptyList(), prefs, onClick, onLong)
        favAdapter = AppAdapter(emptyList(), prefs, onClick, onLong)
        appsList.adapter = appsAdapter
        favList.adapter = favAdapter
    }

    private fun applyPrefs() {
        val cols = prefs.columns.coerceIn(3, 7)
        appsList.layoutManager = GridLayoutManager(this, cols)
        favList.layoutManager = GridLayoutManager(this, cols)

        searchBox.visibility = if (prefs.showSearch) View.VISIBLE else View.GONE

        val dim = prefs.dim.coerceIn(0, 80)
        val alpha = (dim * 255 / 100)
        root.setBackgroundColor(Color.argb(alpha, 0, 0, 0))

        val accent = prefs.accent
        favLabel.setTextColor(accent)
        findViewById<TextView>(R.id.allAppsLabel).setTextColor(accent)

        // refresh adapters to pick up text size / accent
        if (::allApps.isInitialized) {
            filterApps(searchBox.text?.toString().orEmpty())
            refreshFavorites()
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
            .distinctBy { it.packageName + it.label }
            .sortedBy { it.label.lowercase(Locale.getDefault()) }

        appsAdapter.update(allApps)
        refreshFavorites()
    }

    private fun filterApps(query: String) {
        val q = query.trim().lowercase(Locale.getDefault())
        val filtered = if (q.isEmpty()) allApps else allApps.filter {
            it.label.lowercase(Locale.getDefault()).contains(q)
        }
        appsAdapter.update(filtered)
        if (filtered.isEmpty() && q.isNotEmpty()) {
            // keep silent, empty list is clear enough
        }
    }

    private fun refreshFavorites() {
        val favSet = prefs.getFavorites()
        val favs = allApps.filter { favSet.contains(it.packageName) }
        favAdapter.update(favs)
        favLabel.visibility = if (favs.isEmpty()) View.GONE else View.VISIBLE
        favList.visibility = if (favs.isEmpty()) View.GONE else View.VISIBLE
    }

    private fun launchApp(app: AppEntry) {
        val intent = packageManager.getLaunchIntentForPackage(app.packageName)
        if (intent != null) {
            startActivity(intent)
        } else {
            Toast.makeText(this, "No se pudo abrir ${app.label}", Toast.LENGTH_SHORT).show()
        }
    }

    private fun toggleFav(app: AppEntry) {
        val added = prefs.toggleFavorite(app.packageName)
        val msg = if (added) "${app.label} agregado a favoritos" else "${app.label} quitado de favoritos"
        Toast.makeText(this, msg, Toast.LENGTH_SHORT).show()
        refreshFavorites()
        filterApps(searchBox.text?.toString().orEmpty())
    }

    override fun onBackPressed() {
        // Launcher: do nothing on back to avoid leaving home
        if (searchBox.text.isNotEmpty()) {
            searchBox.setText("")
        }
    }
}
