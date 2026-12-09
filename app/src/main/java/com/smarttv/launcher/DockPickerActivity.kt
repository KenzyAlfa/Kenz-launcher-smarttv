package com.smarttv.launcher

import android.app.Activity
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.CheckBox
import android.widget.ImageView
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast
import java.util.Locale

/** Pilih 5 aplikasi untuk dock (1 baris, 5 aplikasi). */
class DockPickerActivity : Activity() {

    private data class AppRow(val label: String, val pkg: String, val icon: android.graphics.drawable.Drawable?)

    private lateinit var listView: ListView
    private var apps: List<AppRow> = emptyList()
    private val selected = LinkedHashSet<String>()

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
        setContentView(R.layout.activity_picker)
        findViewById<TextView>(R.id.picker_title).text = "Pilih 5 Aplikasi Dock"
        findViewById<TextView>(R.id.picker_hint).text =
            "Ketuk aplikasi untuk memilih / membatalkan. Maksimal 5 aplikasi. Pilihan tersimpan otomatis."
        listView = findViewById(R.id.picker_list)
        selected.addAll(Prefs.getDock())
        loadApps()
        listView.adapter = DockAdapter()
        listView.setOnItemClickListener { _, _, pos, _ ->
            val pkg = apps[pos].pkg
            if (selected.contains(pkg)) {
                selected.remove(pkg)
            } else {
                if (selected.size >= 5) {
                    Toast.makeText(this, "Dock hanya muat 5 aplikasi", Toast.LENGTH_SHORT).show()
                    return@setOnItemClickListener
                }
                selected.add(pkg)
            }
            Prefs.setDock(selected.toList())
            (listView.adapter as BaseAdapter).notifyDataSetChanged()
        }
    }

    private fun loadApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = pm.queryIntentActivities(intent, 0)
        val map = LinkedHashMap<String, AppRow>()
        for (ri in list) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName) continue
            // Ikon ASLI tiap aplikasi dari PackageManager — jangan pernah
            // pakai ikon generik/placeholder. Cadangan tetap ikon asli.
            val icon = ri.loadIcon(pm)
                ?: try { pm.getApplicationIcon(pkg) } catch (e: Exception) { null }
            map[pkg] = AppRow(ri.loadLabel(pm).toString(), pkg, icon)
        }
        apps = map.values.sortedBy { it.label.lowercase(Locale.US) }
    }

    private inner class DockAdapter : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(p: Int) = apps[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(pos: Int, convertView: View?, parent: ViewGroup?): View {
            val v = convertView ?: layoutInflater.inflate(R.layout.item_picker_check, parent, false)
            val a = apps[pos]
            v.findViewById<ImageView>(R.id.pick_icon).setImageDrawable(a.icon)
            v.findViewById<TextView>(R.id.pick_label).text = a.label
            v.findViewById<TextView>(R.id.pick_sub).text = a.pkg
            v.findViewById<CheckBox>(R.id.pick_check).isChecked = selected.contains(a.pkg)
            return v
        }
    }
}
