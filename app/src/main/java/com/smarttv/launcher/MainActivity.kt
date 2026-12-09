package com.smarttv.launcher

import android.app.Activity
import android.app.AlarmManager
import android.app.PendingIntent
import android.app.UiModeManager
import android.content.BroadcastReceiver
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.BitmapFactory
import android.graphics.Color
import android.graphics.Typeface
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.ForegroundColorSpan
import android.view.Gravity
import android.view.KeyEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.AdapterView
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

/** Layar utama launcher: jam, cuaca, sholat, bola, grid aplikasi, dock 5 aplikasi. */
class MainActivity : Activity() {

    private lateinit var wallpaperView: ImageView
    private lateinit var clockDate: TextView
    private lateinit var clockTime: TextView
    private lateinit var clockSub: TextView
    private lateinit var clockBox: LinearLayout
    private lateinit var weatherTemp: TextView
    private lateinit var weatherCond: TextView
    private lateinit var weatherMeta: TextView
    private lateinit var prayerRow: LinearLayout
    private lateinit var prayerNext: TextView
    private lateinit var footballText: TextView
    private lateinit var appsGrid: GridView
    private lateinit var dockRow: LinearLayout
    private lateinit var dockCallout: TextView
    private lateinit var settingsBtn: TextView
    private lateinit var hintText: TextView

    private val handler = Handler(Looper.getMainLooper())
    private var apps: List<AppEntry> = emptyList()
    private var currentPrayer: Api.PrayerDay? = null

    data class AppEntry(val label: String, val pkg: String, val icon: Drawable?)

    private val refreshReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == "com.smarttv.launcher.DATA_UPDATED") loadDataAsync()
        }
    }

    private val clockTick = object : Runnable {
        override fun run() {
            updateClock()
            updatePrayerCountdown()
            handler.postDelayed(this, 1000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        Prefs.init(this)
        applyPhoneGuard()
        makeTransparentSystemUi()
        setContentView(R.layout.activity_main)
        bindViews()
        applyWallpaper()
        applyClockStyle()
        loadApps()
        loadDock()
        settingsBtn.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        appsGrid.onItemClickListener = AdapterView.OnItemClickListener { _, _, pos, _ ->
            launchApp(apps.getOrNull(pos)?.pkg)
        }
        // Data dari cache dulu (cepat), lalu segarkan dari internet
        showCachedData()
        loadDataAsync()
        WeatherRefreshReceiver.schedule(this)
        registerReceiver(refreshReceiver, IntentFilter("com.smarttv.launcher.DATA_UPDATED"))
        handler.post(clockTick)
    }

    override fun onResume() {
        super.onResume()
        applyWallpaper()
        applyClockStyle()
        loadDock()
        updateClock()
    }

    override fun onDestroy() {
        super.onDestroy()
        handler.removeCallbacks(clockTick)
        try { unregisterReceiver(refreshReceiver) } catch (e: Exception) { }
    }

    /**
     * PHONE GUARD: launcher ini hanya untuk Smart TV. Di HP, komponen HOME
     * (alias HomeAlias) dimatikan sekali saat pertama dibuka, supaya aplikasi
     * tidak mengambil alih home screen HP — aplikasi tetap bisa dibuka normal
     * dari daftar aplikasi. Di TV, HOME tetap aktif. CATEGORY_HOME tetap ada
     * di manifest (TV butuh itu); yang dimatikan hanya alias-nya di perangkat
     * bukan-TV.
     */
    private fun applyPhoneGuard() {
        if (Prefs.phoneGuardDone) return
        Prefs.phoneGuardDone = true
        if (isTelevision()) return
        try {
            packageManager.setComponentEnabledSetting(
                ComponentName(this, "com.smarttv.launcher.HomeAlias"),
                PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP
            )
        } catch (e: Exception) { }
        Toast.makeText(
            this,
            "Aplikasi ini untuk Smart TV; di HP hanya bisa dibuka sebagai aplikasi biasa",
            Toast.LENGTH_LONG
        ).show()
    }

    /** Benar bila perangkat ini TV (UiModeManager). */
    private fun isTelevision(): Boolean {
        val uiMode = getSystemService(Context.UI_MODE_SERVICE) as? UiModeManager
            ?: return false
        return uiMode.currentModeType == Configuration.UI_MODE_TYPE_TELEVISION
    }

    /** System UI transparan gaya iPhone: status bar & nav bar tembus pandang. */
    private fun makeTransparentSystemUi() {
        window.addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)
        window.statusBarColor = Color.TRANSPARENT
        window.navigationBarColor = Color.TRANSPARENT
        window.decorView.systemUiVisibility = (
            View.SYSTEM_UI_FLAG_LAYOUT_STABLE
                or View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                or View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_FULLSCREEN
                or View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                or View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                )
        window.addFlags(WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS)
    }

    private fun bindViews() {
        wallpaperView = findViewById(R.id.wallpaper)
        clockDate = findViewById(R.id.clock_date)
        clockTime = findViewById(R.id.clock_time)
        clockSub = findViewById(R.id.clock_sub)
        clockBox = findViewById(R.id.clock_box)
        weatherTemp = findViewById(R.id.weather_temp)
        weatherCond = findViewById(R.id.weather_cond)
        weatherMeta = findViewById(R.id.weather_meta)
        prayerRow = findViewById(R.id.prayer_row)
        prayerNext = findViewById(R.id.prayer_next)
        footballText = findViewById(R.id.football_text)
        appsGrid = findViewById(R.id.apps_grid)
        dockRow = findViewById(R.id.dock_row)
        dockCallout = findViewById(R.id.dock_callout)
        settingsBtn = findViewById(R.id.settings_btn)
        hintText = findViewById(R.id.hint_text)
    }

    // ------------------------------------------------------------- WALLPAPER
    private fun applyWallpaper() {
        val key = Prefs.wallpaper
        try {
            if (key == "custom") {
                val f = File(filesDir, "wallpaper_custom.webp")
                if (f.exists()) {
                    wallpaperView.setImageBitmap(BitmapFactory.decodeFile(f.absolutePath))
                    return
                }
            } else if (key.startsWith("scene:")) {
                // Night Scenes: gradien gelap bawaan (tanpa file gambar)
                val res = when (key.substringAfter(":")) {
                    "golden" -> R.drawable.scene_golden_hour
                    "water" -> R.drawable.scene_waterline
                    "fog" -> R.drawable.scene_fog
                    else -> R.drawable.scene_night
                }
                wallpaperView.setImageResource(res)
                return
            } else if (key.startsWith("builtin:")) {
                val idx = key.substringAfter(":").toIntOrNull() ?: 0
                val names = arrayOf(
                    "wallpapers/goku_ssj2.webp", "wallpapers/goku_ssj3.webp",
                    "wallpapers/goku_ssj4.webp", "wallpapers/super_vegeta.webp",
                    "wallpapers/vegeta_ssj4.webp"
                )
                val name = names.getOrNull(idx) ?: names[0]
                assets.open(name).use { wallpaperView.setImageBitmap(BitmapFactory.decodeStream(it)) }
                return
            }
        } catch (e: Exception) { }
        wallpaperView.setImageResource(R.drawable.wallpaper_fallback)
    }

    // ------------------------------------------------------------- JAM
    private fun updateClock() {
        val now = Date()
        val dateFmt = SimpleDateFormat("EEEE, d MMMM yyyy", Locale("in", "ID")).apply {
            timeZone = Api.WIB
        }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = Api.WIB }
        val secFmt = SimpleDateFormat(":ss", Locale.US).apply { timeZone = Api.WIB }
        clockDate.text = dateFmt.format(now)
        clockTime.text = timeFmt.format(now)
        if (Prefs.clockStyle == "duo") {
            val cal = Calendar.getInstance(Api.WIB)
            val h = cal.get(Calendar.HOUR_OF_DAY)
            val greet = when (h) {
                in 5..10 -> "Selamat pagi"
                in 11..14 -> "Selamat siang"
                in 15..18 -> "Selamat sore"
                else -> "Selamat malam"
            }
            clockSub.text = "$greet  •  WIB ${secFmt.format(now)}"
        } else {
            clockSub.text = "WIB  ${secFmt.format(now)}"
        }
    }

    /** 6 gaya widget jam: iPhone Duo (default), iPhone, Samsung, Pixel, Xiaomi, Oppo. */
    private fun applyClockStyle() {
        val thin = Typeface.create("sans-serif-light", Typeface.NORMAL)
        val normal = Typeface.create("sans-serif", Typeface.NORMAL)
        val bold = Typeface.create("sans-serif", Typeface.BOLD)
        val medium = Typeface.create("sans-serif-medium", Typeface.NORMAL)
        when (Prefs.clockStyle) {
            "duo" -> { // iPhone Duo ala tvOS: jam kaca raksasa dalam kartu kaca
                clockTime.typeface = thin; clockTime.textSize = 150f
                clockTime.setTextColor(Color.WHITE)
                clockDate.typeface = medium; clockDate.textSize = 24f
                clockDate.setTextColor(Color.parseColor("#E6FFFFFF"))
                clockSub.typeface = normal; clockSub.textSize = 20f
                clockSub.setTextColor(Color.parseColor("#FFD54F"))
                clockBox.setBackgroundResource(R.drawable.glass_card)
                clockBox.setPadding(48, 28, 48, 28)
            }
            "samsung" -> { // One UI: tebal, dalam pil kaca
                clockTime.typeface = bold; clockTime.textSize = 84f
                clockTime.setTextColor(Color.WHITE)
                clockDate.typeface = normal; clockDate.textSize = 22f
                clockSub.typeface = normal; clockSub.textSize = 18f
                clockBox.setBackgroundResource(R.drawable.glass_pill)
                clockBox.setPadding(36, 20, 36, 20)
            }
            "pixel" -> { // Pixel "At a glance": ringkas, aksen biru
                clockTime.typeface = normal; clockTime.textSize = 72f
                clockTime.setTextColor(Color.WHITE)
                clockDate.typeface = medium; clockDate.textSize = 22f
                clockDate.setTextColor(Color.parseColor("#8AB4F8"))
                clockSub.typeface = normal; clockSub.textSize = 18f
                clockBox.setBackgroundResource(0)
                clockBox.setPadding(8, 8, 8, 8)
            }
            "xiaomi" -> { // MIUI: angka raksasa tipis, aksen oranye
                clockTime.typeface = thin; clockTime.textSize = 112f
                clockTime.setTextColor(Color.WHITE)
                clockDate.typeface = normal; clockDate.textSize = 20f
                clockSub.typeface = bold; clockSub.textSize = 20f
                clockSub.setTextColor(Color.parseColor("#FF8A00"))
                clockBox.setBackgroundResource(0)
                clockBox.setPadding(8, 8, 8, 8)
            }
            "oppo" -> { // ColorOS: dalam kartu kaca membulat
                clockTime.typeface = medium; clockTime.textSize = 80f
                clockTime.setTextColor(Color.WHITE)
                clockDate.typeface = normal; clockDate.textSize = 20f
                clockSub.typeface = normal; clockSub.textSize = 18f
                clockBox.setBackgroundResource(R.drawable.glass_card)
                clockBox.setPadding(36, 24, 36, 24)
            }
            else -> { // iPhone (iOS): tipis besar, tanpa latar
                clockTime.typeface = thin; clockTime.textSize = 96f
                clockTime.setTextColor(Color.WHITE)
                clockDate.typeface = normal; clockDate.textSize = 22f
                clockDate.setTextColor(Color.parseColor("#CCFFFFFF"))
                clockSub.typeface = normal; clockSub.textSize = 18f
                clockSub.setTextColor(Color.parseColor("#CCFFFFFF"))
                clockBox.setBackgroundResource(0)
                clockBox.setPadding(8, 8, 8, 8)
            }
        }
    }

    // ------------------------------------------------------------- APLIKASI
    private fun loadApps() {
        val pm = packageManager
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        val list = pm.queryIntentActivities(intent, 0)
        val map = LinkedHashMap<String, AppEntry>()
        for (ri in list) {
            val pkg = ri.activityInfo.packageName
            if (pkg == packageName) continue
            val label = ri.loadLabel(pm).toString()
            // Ikon ASLI tiap aplikasi dari PackageManager — jangan pernah
            // pakai ikon generik/placeholder. Cadangan tetap ikon asli.
            val icon = ri.loadIcon(pm)
                ?: try { pm.getApplicationIcon(pkg) } catch (e: Exception) { null }
            map[pkg] = AppEntry(label, pkg, icon)
        }
        apps = map.values.sortedBy { it.label.lowercase(Locale.US) }
        appsGrid.adapter = AppsAdapter()
    }

    private inner class AppsAdapter : BaseAdapter() {
        override fun getCount() = apps.size
        override fun getItem(p: Int) = apps[p]
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(pos: Int, convertView: View?, parent: ViewGroup?): View {
            val v = convertView ?: layoutInflater.inflate(R.layout.item_app, parent, false)
            val icon = v.findViewById<ImageView>(R.id.app_icon)
            val label = v.findViewById<TextView>(R.id.app_label)
            val e = apps[pos]
            icon.setImageDrawable(e.icon)
            label.text = e.label
            return v
        }
    }

    private fun launchApp(pkg: String?) {
        if (pkg.isNullOrEmpty()) return
        val intent = packageManager.getLaunchIntentForPackage(pkg)
        if (intent != null) {
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            try { startActivity(intent) } catch (e: Exception) {
                Toast.makeText(this, "Tidak bisa membuka aplikasi", Toast.LENGTH_SHORT).show()
            }
        }
    }

    // ------------------------------------------------------------- DOCK
    private fun loadDock() {
        dockRow.removeAllViews()
        val pm = packageManager
        val dockPkgs = Prefs.getDock()
        if (dockPkgs.isEmpty()) {
            val tv = TextView(this).apply {
                text = "Dock kosong — atur 5 aplikasi di Pengaturan > Aplikasi Dock"
                setTextColor(Color.parseColor("#CCFFFFFF")); textSize = 16f
                setPadding(16, 16, 16, 16)
            }
            dockRow.addView(tv)
            return
        }
        for (pkg in dockPkgs) {
            val item = layoutInflater.inflate(R.layout.item_dock, dockRow, false)
            val icon = item.findViewById<ImageView>(R.id.dock_icon)
            val label = item.findViewById<TextView>(R.id.dock_label)
            var appName = pkg
            try {
                val ai = pm.getApplicationInfo(pkg, 0)
                icon.setImageDrawable(pm.getApplicationIcon(ai))
                appName = pm.getApplicationLabel(ai).toString()
                label.text = appName
            } catch (e: Exception) {
                label.text = pkg
            }
            item.isFocusable = true
            item.isFocusableInTouchMode = true
            item.setOnClickListener { launchApp(pkg) }
            item.setOnFocusChangeListener { v, hasFocus ->
                v.setBackgroundResource(if (hasFocus) R.drawable.dock_focus_ring else 0)
                if (hasFocus) {
                    // Callout ala tvOS: nama aplikasi melayang di atas dock
                    dockCallout.text = appName
                    dockCallout.visibility = View.VISIBLE
                } else {
                    dockCallout.visibility = View.INVISIBLE
                }
            }
            dockRow.addView(item)
        }
    }

    // ------------------------------------------------------------- DATA
    private fun showCachedData() {
        if (Prefs.lastWeatherJson.isNotEmpty())
            Api.weatherFromJson(Prefs.lastWeatherJson)?.let { showWeather(it) }
        if (Prefs.lastPrayerJson.isNotEmpty())
            Api.prayerFromJson(Prefs.lastPrayerJson)?.let { showPrayer(it) }
        if (Prefs.lastFootballJson.isNotEmpty())
            showFootball(Api.matchesFromJson(Prefs.lastFootballJson))
    }

    private fun loadDataAsync() {
        Thread {
            // Cuaca (lokasi IP sekali saja bila belum pernah diset manual)
            try {
                val w = Api.fetchWeather(Prefs.latitude, Prefs.longitude)
                if (w != null) {
                    Prefs.lastWeatherJson = Api.weatherToJson(w)
                    runOnUiThread { showWeather(w) }
                }
            } catch (e: Exception) { }
            // Sholat hari ini (MyQuran / Kemenag)
            try {
                val p = Api.fetchPrayerToday(Prefs.cityId)
                if (p != null) {
                    Prefs.lastPrayerJson = Api.prayerToJson(p)
                    runOnUiThread { showPrayer(p) }
                }
            } catch (e: Exception) { }
            // Jadwal bola 7 liga
            try {
                val m = Api.fetchFootball()
                if (m.isNotEmpty()) {
                    Prefs.lastFootballJson = Api.matchesToJson(m)
                    runOnUiThread { showFootball(m) }
                }
            } catch (e: Exception) { }
        }.start()
    }

    private fun showWeather(w: Api.Weather) {
        weatherTemp.text = "${w.temp.toInt()}°C"
        weatherCond.text = w.condition
        weatherMeta.text = "${Prefs.cityName}  •  Angin ${w.wind.toInt()} km/j  •  Lembap ${w.humidity}%"
    }

    private fun showPrayer(p: Api.PrayerDay) {
        currentPrayer = p
        prayerRow.removeAllViews()
        val items = listOf(
            "Subuh" to p.subuh, "Dzuhur" to p.dzuhur, "Ashar" to p.ashar,
            "Maghrib" to p.maghrib, "Isya" to p.isya
        )
        for ((name, time) in items) {
            val col = LinearLayout(this).apply {
                orientation = LinearLayout.VERTICAL
                gravity = Gravity.CENTER
                setPadding(10, 6, 10, 6)
            }
            val n = TextView(this).apply {
                text = name; setTextColor(Color.parseColor("#CCFFFFFF")); textSize = 15f
                gravity = Gravity.CENTER
            }
            val t = TextView(this).apply {
                text = time; setTextColor(Color.WHITE); textSize = 20f
                typeface = Typeface.create("sans-serif", Typeface.BOLD)
                gravity = Gravity.CENTER
            }
            col.addView(n); col.addView(t)
            prayerRow.addView(col, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        }
        updatePrayerCountdown()
    }

    /** Sholat berikutnya + hitung mundur, diperbarui tiap detik. */
    private fun updatePrayerCountdown() {
        val p = currentPrayer ?: return
        val cal = Calendar.getInstance(Api.WIB)
        val nowMin = cal.get(Calendar.HOUR_OF_DAY) * 60 + cal.get(Calendar.MINUTE)
        val nowSec = nowMin * 60 + cal.get(Calendar.SECOND)
        val list = listOf(
            "Subuh" to p.subuh, "Dzuhur" to p.dzuhur, "Ashar" to p.ashar,
            "Maghrib" to p.maghrib, "Isya" to p.isya
        )
        var nextName = "Subuh"; var nextSec = 24 * 3600 + parseMin(p.subuh) * 60
        for ((name, t) in list) {
            val s = parseMin(t) * 60
            if (s > nowSec) { nextName = name; nextSec = s; break }
        }
        var diff = nextSec - nowSec
        if (diff < 0) diff += 24 * 3600
        val h = diff / 3600; val m = (diff % 3600) / 60; val s = diff % 60
        prayerNext.text = "Berikutnya: $nextName dalam %02d:%02d:%02d".format(h, m, s)
    }

    private fun parseMin(t: String): Int {
        val parts = t.split(":")
        return try { parts[0].toInt() * 60 + parts[1].toInt() } catch (e: Exception) { 0 }
    }

    private fun showFootball(matches: List<Api.Match>) {
        val now = Date()
        val upcoming = matches.filter { it.date.after(now) || it.state == "in" }.take(6)
        val sb = SpannableStringBuilder()
        val dayFmt = SimpleDateFormat("EEE, d MMM", Locale("in", "ID")).apply { timeZone = Api.WIB }
        val timeFmt = SimpleDateFormat("HH:mm", Locale.US).apply { timeZone = Api.WIB }
        if (upcoming.isEmpty()) {
            sb.append("Jadwal bola belum tersedia — periksa internet.")
        } else {
            for (m in upcoming) {
                val lineStart = sb.length
                val tag = when {
                    m.state == "in" -> "● LIVE "
                    Api.isTomorrow(m.date) -> "▶ BESOK "
                    Api.isToday(m.date) -> "HARI INI "
                    else -> ""
                }
                val score = if (m.homeScore != null && m.awayScore != null)
                    " ${m.homeScore}-${m.awayScore}" else ""
                sb.append("$tag${dayFmt.format(m.date)} ${timeFmt.format(m.date)}  ${m.home} vs ${m.away}$score  •  ${m.league}\n")
                if (Api.isTomorrow(m.date) || m.state == "in") {
                    sb.setSpan(ForegroundColorSpan(Color.parseColor("#FFD54F")),
                        lineStart, sb.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
                }
            }
        }
        footballText.text = sb
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        // Tombol MENU remote -> buka Pengaturan
        if (keyCode == KeyEvent.KEYCODE_MENU) {
            startActivity(Intent(this, SettingsActivity::class.java))
            return true
        }
        return super.onKeyDown(keyCode, event)
    }

    companion object {
        /** Pasang alarm refresh cuaca tiap 30 menit. */
        fun scheduleWeather(context: Context) = WeatherRefreshReceiver.schedule(context)
    }
}
