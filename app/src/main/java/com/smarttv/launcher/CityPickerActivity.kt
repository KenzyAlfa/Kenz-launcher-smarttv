package com.smarttv.launcher

import android.app.Activity
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.ListView
import android.widget.TextView
import android.widget.Toast

/** Pilih kota — dipakai untuk cuaca (Open-Meteo) dan sholat (MyQuran/Kemenag). */
class CityPickerActivity : Activity() {

    private lateinit var listView: ListView
    private var cities: List<Prefs.CityInfo> = Prefs.KNOWN_CITIES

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
        findViewById<TextView>(R.id.picker_title).text = "Pilih Kota"
        findViewById<TextView>(R.id.picker_hint).text =
            "Kota dipakai untuk ramalan cuaca dan waktu sholat (data Kemenag via MyQuran)."
        listView = findViewById(R.id.picker_list)
        listView.adapter = CityAdapter()
        listView.setOnItemClickListener { _, _, pos, _ ->
            val c = cities[pos]
            Prefs.cityId = c.id
            Prefs.cityName = c.name
            Prefs.latitude = c.lat
            Prefs.longitude = c.lon
            // Segarkan data untuk kota baru
            Prefs.lastWeatherJson = ""
            Prefs.lastPrayerJson = ""
            sendBroadcast(android.content.Intent("com.smarttv.launcher.DATA_UPDATED"))
            WeatherRefreshReceiver.refreshNow(this)
            Toast.makeText(this, "Kota: ${c.name}", Toast.LENGTH_SHORT).show()
            finish()
        }
        // Coba lengkapi daftar kota dari API MyQuran (tanpa key)
        Thread {
            try {
                val remote = Api.fetchCityList()
                if (remote.isNotEmpty()) {
                    val merged = ArrayList<Prefs.CityInfo>()
                    val knownByName = Prefs.KNOWN_CITIES.associateBy { it.name.lowercase() }
                    for (rc in remote) {
                        val known = knownByName[rc.name.lowercase()]
                        if (known != null) merged.add(known)
                        else merged.add(Prefs.CityInfo(rc.id, rc.name, -6.2088, 106.8456))
                    }
                    // Kota yang sudah dikenal tapi tidak ada di daftar API tetap tampil
                    for (k in Prefs.KNOWN_CITIES) {
                        if (merged.none { it.id == k.id }) merged.add(k)
                    }
                    cities = merged.sortedBy { it.name }
                    runOnUiThread { (listView.adapter as BaseAdapter).notifyDataSetChanged() }
                }
            } catch (e: Exception) { }
        }.start()
    }

    private inner class CityAdapter : BaseAdapter() {
        override fun getCount() = cities.size
        override fun getItem(p: Int) = cities[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(pos: Int, convertView: View?, parent: ViewGroup?): View {
            val v = convertView ?: layoutInflater.inflate(R.layout.item_picker_simple, parent, false)
            val c = cities[pos]
            v.findViewById<TextView>(R.id.pick_label).text = c.name
            val mark = if (c.id == Prefs.cityId) "  ✓" else ""
            v.findViewById<TextView>(R.id.pick_sub).text = "ID MyQuran ${c.id}$mark"
            return v
        }
    }
}
