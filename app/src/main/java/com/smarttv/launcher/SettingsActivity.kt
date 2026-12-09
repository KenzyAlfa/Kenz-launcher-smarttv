package com.smarttv.launcher

import android.app.Activity
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

/**
 * Pengaturan gaya iPhone (iOS Settings): daftar berkelompok,
 * ikon berwarna + panah chevron di tiap baris.
 */
class SettingsActivity : Activity() {

    private sealed class Row {
        data class Header(val title: String) : Row()
        data class Item(
            val icon: String, val color: String, val title: String,
            val value: String, val action: String
        ) : Row()
    }

    private lateinit var listView: ListView
    private val rows = ArrayList<Row>()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                )
        setContentView(R.layout.activity_settings)
        listView = findViewById(R.id.settings_list)
        findViewById<TextView>(R.id.settings_title).text = "Pengaturan"
        buildRows()
        listView.adapter = SettingsAdapter()
        listView.onItemClickListener = AdapterView.OnItemClickListener { _, _, pos, _ ->
            val row = rows.getOrNull(pos) as? Row.Item ?: return@OnItemClickListener
            when (row.action) {
                "wallpaper" -> startActivity(Intent(this, WallpaperPickerActivity::class.java))
                "clock" -> cycleClockStyle()
                "city" -> startActivity(Intent(this, CityPickerActivity::class.java))
                "dock" -> startActivity(Intent(this, DockPickerActivity::class.java))
                "refresh_weather" -> {
                    WeatherRefreshReceiver.refreshNow(this)
                    Toast.makeText(this, "Memperbarui cuaca…", Toast.LENGTH_SHORT).show()
                }
                "about" -> Toast.makeText(
                    this,
                    "Smart TV Launcher v1.1.0 — gratis, tanpa iklan.\nData: ESPN • Open-Meteo • MyQuran (Kemenag)",
                    Toast.LENGTH_LONG
                ).show()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        buildRows()
        (listView.adapter as? BaseAdapter)?.notifyDataSetChanged()
    }

    private fun buildRows() {
        rows.clear()
        rows.add(Row.Header("Tampilan"))
        rows.add(Row.Item("◐", "#5AC8FA", "Wallpaper", wallpaperName(), "wallpaper"))
        rows.add(Row.Item("◷", "#34C759", "Gaya Jam", clockStyleName(), "clock"))
        rows.add(Row.Header("Lokasi"))
        rows.add(Row.Item("⌖", "#FF9500", "Kota (Cuaca & Sholat)", Prefs.cityName, "city"))
        rows.add(Row.Header("Dock"))
        rows.add(Row.Item("▦", "#AF52DE", "Aplikasi Dock", "${Prefs.getDock().size} dari 5 aplikasi", "dock"))
        rows.add(Row.Header("Data"))
        rows.add(Row.Item("↻", "#007AFF", "Perbarui Cuaca Sekarang", "Otomatis tiap 30 menit", "refresh_weather"))
        rows.add(Row.Header("Tentang"))
        rows.add(Row.Item("ℹ", "#8E8E93", "Tentang Aplikasi", "Smart TV Launcher v1.1.0", "about"))
    }

    private fun wallpaperName(): String {
        val w = Prefs.wallpaper
        return when {
            w == "custom" -> "Dari Galeri"
            w.startsWith("scene:") -> when (w.substringAfter(":")) {
                "golden" -> "Night Scene: Golden Hour"
                "water" -> "Night Scene: Waterline"
                "fog" -> "Night Scene: Fog"
                else -> "Night Scene: Night"
            }
            w.startsWith("builtin:") -> arrayOf(
                "Goku SSJ2", "Goku SSJ3", "Goku SSJ4", "Super Vegeta", "Vegeta SSJ4"
            ).getOrNull(w.substringAfter(":").toIntOrNull() ?: 0) ?: "Bawaan"
            else -> "Bawaan"
        }
    }

    private fun clockStyleName(): String = when (Prefs.clockStyle) {
        "duo" -> "iPhone Duo (Kaca Raksasa)"
        "samsung" -> "Samsung (One UI)"
        "pixel" -> "Google Pixel"
        "xiaomi" -> "Xiaomi (MIUI)"
        "oppo" -> "Oppo (ColorOS)"
        else -> "iPhone (iOS)"
    }

    /** Ganti gaya jam berurutan tiap kali baris diketuk. */
    private fun cycleClockStyle() {
        val order = listOf("duo", "iphone", "samsung", "pixel", "xiaomi", "oppo")
        val next = order[(order.indexOf(Prefs.clockStyle) + 1) % order.size]
        Prefs.clockStyle = next
        Toast.makeText(this, "Gaya jam: ${clockStyleName()}", Toast.LENGTH_SHORT).show()
        buildRows()
        (listView.adapter as? BaseAdapter)?.notifyDataSetChanged()
    }

    private inner class SettingsAdapter : BaseAdapter() {
        override fun getCount() = rows.size
        override fun getItem(p: Int) = rows[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getViewTypeCount() = 2
        override fun getItemViewType(p: Int) = if (rows[p] is Row.Header) 0 else 1
        override fun isEnabled(p: Int) = rows[p] is Row.Item

        override fun getView(pos: Int, convertView: View?, parent: ViewGroup?): View {
            val row = rows[pos]
            if (row is Row.Header) {
                val v = convertView ?: layoutInflater.inflate(R.layout.item_settings_header, parent, false)
                v.findViewById<TextView>(R.id.header_text).text = row.title.uppercase()
                return v
            }
            val item = row as Row.Item
            val v = convertView ?: layoutInflater.inflate(R.layout.item_settings_row, parent, false)
            val iconBox = v.findViewById<TextView>(R.id.row_icon)
            iconBox.text = item.icon
            (iconBox.background.mutate() as android.graphics.drawable.GradientDrawable)
                .setColor(Color.parseColor(item.color))
            v.findViewById<TextView>(R.id.row_title).text = item.title
            v.findViewById<TextView>(R.id.row_value).text = item.value
            v.findViewById<ImageView>(R.id.row_chevron).setImageResource(R.drawable.ic_chevron)
            return v
        }
    }
}
