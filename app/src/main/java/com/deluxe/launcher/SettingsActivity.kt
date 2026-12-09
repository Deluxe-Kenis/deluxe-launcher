package com.deluxe.launcher

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.view.ViewGroup
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs

    private val accentOptions = listOf(
        0xFF7C9CFF.toInt(), // blue
        0xFF7EE7A0.toInt(), // green
        0xFFFFB86B.toInt(), // orange
        0xFFFF7A90.toInt(), // pink
        0xFFE6E06A.toInt(), // yellow
        0xFFB18CFF.toInt(), // purple
        0xFFFFFFFF.toInt()  // white
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        prefs = Prefs(this)

        val seekColumns = findViewById<SeekBar>(R.id.seekColumns)
        val seekText = findViewById<SeekBar>(R.id.seekText)
        val seekDim = findViewById<SeekBar>(R.id.seekDim)
        val valColumns = findViewById<TextView>(R.id.valColumns)
        val valText = findViewById<TextView>(R.id.valText)
        val valDim = findViewById<TextView>(R.id.valDim)
        val switchSearch = findViewById<SwitchCompat>(R.id.switchSearch)
        val switchDark = findViewById<SwitchCompat>(R.id.switchDark)
        val accentRow = findViewById<LinearLayout>(R.id.accentRow)

        seekColumns.progress = (prefs.columns - 3).coerceIn(0, 4)
        valColumns.text = prefs.columns.toString()
        seekColumns.setOnSeekBarChangeListener(simpleListener { p ->
            val v = p + 3
            valColumns.text = v.toString()
            prefs.columns = v
        })

        seekText.progress = (prefs.textSize - 10).coerceIn(0, 10)
        valText.text = "${prefs.textSize} sp"
        seekText.setOnSeekBarChangeListener(simpleListener { p ->
            val v = p + 10
            valText.text = "$v sp"
            prefs.textSize = v
        })

        seekDim.progress = prefs.dim.coerceIn(0, 80)
        valDim.text = "${prefs.dim}%"
        seekDim.setOnSeekBarChangeListener(simpleListener { p ->
            valDim.text = "$p%"
            prefs.dim = p
        })

        switchSearch.isChecked = prefs.showSearch
        switchSearch.setOnCheckedChangeListener { _, checked -> prefs.showSearch = checked }

        switchDark.isChecked = prefs.darkTheme
        switchDark.setOnCheckedChangeListener { _, checked -> prefs.darkTheme = checked }

        buildAccentRow(accentRow)

        findViewById<Button>(R.id.btnClose).setOnClickListener { finish() }
    }

    private fun buildAccentRow(row: LinearLayout) {
        row.removeAllViews()
        val size = (44 * resources.displayMetrics.density).toInt()
        val margin = (8 * resources.displayMetrics.density).toInt()
        accentOptions.forEach { color ->
            val v = android.view.View(this)
            val lp = LinearLayout.LayoutParams(size, size)
            lp.marginEnd = margin
            v.layoutParams = lp
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(color)
                setStroke(if (color == prefs.accent) 6 else 2, Color.WHITE)
            }
            v.background = bg
            v.setOnClickListener {
                prefs.accent = color
                buildAccentRow(row)
            }
            row.addView(v)
        }
    }

    private fun simpleListener(onChange: (Int) -> Unit): SeekBar.OnSeekBarChangeListener {
        return object : SeekBar.OnSeekBarChangeListener {
            override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                onChange(progress)
            }
            override fun onStartTrackingTouch(seekBar: SeekBar?) {}
            override fun onStopTrackingTouch(seekBar: SeekBar?) {}
        }
    }
}
