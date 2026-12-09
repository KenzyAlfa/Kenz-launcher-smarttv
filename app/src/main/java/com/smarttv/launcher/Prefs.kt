package com.smarttv.launcher

import android.content.Context
import android.content.SharedPreferences

/** Semua pengaturan aplikasi, disimpan di SharedPreferences. */
object Prefs {
    private const val NAME = "smart_tv_launcher"
    private lateinit var sp: SharedPreferences

    fun init(context: Context) {
        if (!::sp.isInitialized) sp = context.getSharedPreferences(NAME, Context.MODE_PRIVATE)
    }

    private fun e() = sp.edit()

    // --- Gaya jam: duo | iphone | samsung | pixel | xiaomi | oppo ---
    // Default "duo": jam kaca raksasa ala tvOS (iPhone Duo).
    var clockStyle: String
        get() = sp.getString("clock_style", "duo") ?: "duo"
        set(v) = e().putString("clock_style", v).apply()

    // --- Phone Guard: sudah dicek sekali (non-TV -> komponen HOME dimatikan) ---
    var phoneGuardDone: Boolean
        get() = sp.getBoolean("phone_guard_done", false)
        set(v) = e().putBoolean("phone_guard_done", v).apply()

    // --- Kota (dipakai cuaca + sholat) ---
    var cityId: Int
        get() = sp.getInt("city_id", 1301) // 1301 = Jakarta (MyQuran)
        set(v) = e().putInt("city_id", v).apply()
    var cityName: String
        get() = sp.getString("city_name", "Jakarta") ?: "Jakarta"
        set(v) = e().putString("city_name", v).apply()
    var latitude: Double
        get() = sp.getString("lat", "-6.2088")!!.toDouble()
        set(v) = e().putString("lat", v.toString()).apply()
    var longitude: Double
        get() = sp.getString("lon", "106.8456")!!.toDouble()
        set(v) = e().putString("lon", v.toString()).apply()

    // --- Wallpaper: "builtin:0".."builtin:4", "scene:night|golden|water|fog", atau "custom" ---
    var wallpaper: String
        get() = sp.getString("wallpaper", "builtin:0") ?: "builtin:0"
        set(v) = e().putString("wallpaper", v).apply()

    // --- Dock: 5 package name ---
    fun getDock(): List<String> {
        val out = ArrayList<String>()
        for (i in 0 until 5) {
            val p = sp.getString("dock_$i", null)
            if (!p.isNullOrEmpty()) out.add(p)
        }
        return out
    }
    fun setDock(packages: List<String>) {
        val ed = e()
        for (i in 0 until 5) ed.putString("dock_$i", packages.getOrNull(i) ?: "")
        ed.apply()
    }

    // --- Cache data terakhir (tampil offline kalau internet mati) ---
    var lastWeatherJson: String
        get() = sp.getString("cache_weather", "") ?: ""
        set(v) = e().putString("cache_weather", v).apply()
    var lastPrayerJson: String
        get() = sp.getString("cache_prayer", "") ?: ""
        set(v) = e().putString("cache_prayer", v).apply()
    var lastFootballJson: String
        get() = sp.getString("cache_football", "") ?: ""
        set(v) = e().putString("cache_football", v).apply()
    var lastCityListJson: String
        get() = sp.getString("cache_cities", "") ?: ""
        set(v) = e().putString("cache_cities", v).apply()

    /** Kota-kota besar Indonesia + koordinat (untuk Open-Meteo) + id MyQuran. */
    val KNOWN_CITIES = listOf(
        CityInfo(1301, "Jakarta", -6.2088, 106.8456),
        CityInfo(1302, "Bandung", -6.9175, 107.6191),
        CityInfo(1303, "Surabaya", -7.2575, 112.7521),
        CityInfo(1304, "Medan", 3.5952, 98.6722),
        CityInfo(1305, "Semarang", -6.9667, 110.4167),
        CityInfo(1306, "Yogyakarta", -7.7956, 110.3695),
        CityInfo(1307, "Makassar", -5.1477, 119.4327),
        CityInfo(1308, "Palembang", -2.9909, 104.7566),
        CityInfo(1309, "Bekasi", -6.2383, 106.9756),
        CityInfo(1310, "Tangerang", -6.1700, 106.6400),
        CityInfo(1311, "Depok", -6.4025, 106.7942),
        CityInfo(1312, "Bogor", -6.5971, 106.8060),
        CityInfo(1313, "Malang", -7.9666, 112.6326),
        CityInfo(1314, "Denpasar", -8.6705, 115.2126),
        CityInfo(1315, "Balikpapan", -1.2379, 116.8528),
        CityInfo(1316, "Batam", 1.0456, 104.0305),
        CityInfo(1317, "Pekanbaru", 0.5071, 101.4478),
        CityInfo(1318, "Padang", -0.9471, 100.4172),
        CityInfo(1319, "Bandar Lampung", -5.4294, 105.2617),
        CityInfo(1320, "Banjarmasin", -3.3194, 114.5908),
        CityInfo(1321, "Manado", 1.4748, 124.8428),
        CityInfo(1322, "Jayapura", -2.5337, 140.7181),
        CityInfo(1323, "Pontianak", -0.0263, 109.3425),
        CityInfo(1324, "Samarinda", -0.5022, 117.1536),
        CityInfo(1325, "Cirebon", -6.7320, 108.5523)
    )

    data class CityInfo(val id: Int, val name: String, val lat: Double, val lon: Double)
}
