package com.deluxe.launcher

import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.widget.Button
import android.widget.LinearLayout
import android.widget.SeekBar
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.widget.SwitchCompat

class SettingsActivity : AppCompatActivity() {

    private lateinit var prefs: Prefs

    private val accentOptions = listOf(
        0xFF7C9CFF.toInt(),
        0xFF7EE7A0.toInt(),
        0xFFFFB86B.toInt(),
        0xFFFF7A90.toInt(),
        0xFFE6E06A.toInt(),
        0xFFB18CFF.toInt(),
        0xFFFFFFFF.toInt()
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContentView(R.layout.activity_settings)
        prefs = Prefs(this)

        val seekHomeColumns = findViewById<SeekBar>(R.id.seekHomeColumns)
        val valHomeColumns = findViewById<TextView>(R.id.valHomeColumns)
        seekHomeColumns.progress = (prefs.homeColumns - 3).coerceIn(0, 3)
        valHomeColumns.text = prefs.homeColumns.toString()
        seekHomeColumns.setOnSeekBarChangeListener(simpleListener { p ->
            val v = p + 3
            valHomeColumns.text = v.toString()
            prefs.homeColumns = v
        })

        val seekHomeRows = findViewById<SeekBar>(R.id.seekHomeRows)
        val valHomeRows = findViewById<TextView>(R.id.valHomeRows)
        seekHomeRows.progress = (prefs.homeRows - 3).coerceIn(0, 4)
        valHomeRows.text = prefs.homeRows.toString()
        seekHomeRows.setOnSeekBarChangeListener(simpleListener { p ->
            val v = p + 3
            valHomeRows.text = v.toString()
            prefs.homeRows = v
        })

        val seekColumns = findViewById<SeekBar>(R.id.seekColumns)
        val valColumns = findViewById<TextView>(R.id.valColumns)
        seekColumns.progress = (prefs.columns - 3).coerceIn(0, 4)
        valColumns.text = prefs.columns.toString()
        seekColumns.setOnSeekBarChangeListener(simpleListener { p ->
            val v = p + 3
            valColumns.text = v.toString()
            prefs.columns = v
        })

        val seekText = findViewById<SeekBar>(R.id.seekText)
        val valText = findViewById<TextView>(R.id.valText)
        seekText.progress = (prefs.textSize - 10).coerceIn(0, 10)
        valText.text = "${prefs.textSize} sp"
        seekText.setOnSeekBarChangeListener(simpleListener { p ->
            val v = p + 10
            valText.text = "$v sp"
            prefs.textSize = v
        })

        val seekDim = findViewById<SeekBar>(R.id.seekDim)
        val valDim = findViewById<TextView>(R.id.valDim)
        seekDim.progress = prefs.dim.coerceIn(0, 80)
        valDim.text = "${prefs.dim}%"
        seekDim.setOnSeekBarChangeListener(simpleListener { p ->
            valDim.text = "$p%"
            prefs.dim = p
        })

        val switchSearch = findViewById<SwitchCompat>(R.id.switchSearch)
        switchSearch.isChecked = prefs.showSearch
        switchSearch.setOnCheckedChangeListener { _, c -> prefs.showSearch = c }

        val switchNames = findViewById<SwitchCompat>(R.id.switchNames)
        switchNames.isChecked = prefs.showAppNames
        switchNames.setOnCheckedChangeListener { _, c -> prefs.showAppNames = c }

        val switchAnimations = findViewById<SwitchCompat>(R.id.switchAnimations)
        switchAnimations.isChecked = prefs.animations
        switchAnimations.setOnCheckedChangeListener { _, c -> prefs.animations = c }

        buildAccentRow(findViewById(R.id.accentRow))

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
