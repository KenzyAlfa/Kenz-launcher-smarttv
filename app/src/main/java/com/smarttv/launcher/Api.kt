package com.smarttv.launcher

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/**
 * Semua sumber data GRATIS tanpa API key:
 * - Jadwal bola : ESPN scoreboard API
 * - Cuaca       : Open-Meteo
 * - Waktu sholat: MyQuran (data Kemenag)
 * - Lokasi IP   : ip-api.com
 */
object Api {
    private const val UA = "SmartTVLauncher/1.0 (Android TV)"

    fun httpGet(urlStr: String, timeoutMs: Int = 12000): String? {
        var conn: HttpURLConnection? = null
        return try {
            val url = URL(urlStr)
            conn = url.openConnection() as HttpURLConnection
            conn.requestMethod = "GET"
            conn.setRequestProperty("User-Agent", UA)
            conn.setRequestProperty("Accept", "application/json")
            conn.connectTimeout = timeoutMs
            conn.readTimeout = timeoutMs
            if (conn.responseCode !in 200..299) return null
            conn.inputStream.bufferedReader(Charsets.UTF_8).use { it.readText() }
        } catch (e: Exception) {
            null
        } finally {
            conn?.disconnect()
        }
    }

    // ------------------------------------------------------------------ BOLA
    data class Match(
        val league: String,
        val date: Date,
        val home: String,
        val away: String,
        val homeScore: String?,
        val awayScore: String?,
        val state: String, // pre | in | post
        val detail: String
    )

    /** slug ESPN -> nama liga yang tampil. */
    val LEAGUES = linkedMapOf(
        "uefa.champions" to "Liga Champions",
        "eng.1" to "Liga Inggris",
        "esp.1" to "La Liga",
        "ita.1" to "Serie A",
        "ger.1" to "Bundesliga",
        "fra.1" to "Ligue 1",
        "idn.1" to "Liga 1 Indonesia"
    )

    /** Ambil semua pertandingan mendatang dari 7 liga, urut tanggal. */
    fun fetchFootball(): List<Match> {
        val out = ArrayList<Match>()
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        for ((slug, leagueName) in LEAGUES) {
            val json = httpGet("https://site.api.espn.com/apis/site/v2/sports/soccer/$slug/scoreboard")
                ?: continue
            try {
                val root = JSONObject(json)
                val events = root.optJSONArray("events") ?: continue
                for (i in 0 until events.length()) {
                    val ev = events.getJSONObject(i)
                    val dateStr = ev.optString("date", "")
                    val date = try { iso.parse(dateStr) } catch (e: Exception) { null } ?: continue
                    val comp = ev.optJSONArray("competitions")?.optJSONObject(0) ?: continue
                    val competitors = comp.optJSONArray("competitors") ?: continue
                    var home = ""; var away = ""
                    var homeScore: String? = null; var awayScore: String? = null
                    for (j in 0 until competitors.length()) {
                        val c = competitors.getJSONObject(j)
                        val name = c.optJSONObject("team")?.optString("displayName", "?") ?: "?"
                        val score = c.optString("score", "").ifEmpty { null }
                        if (c.optString("homeAway") == "home") { home = name; homeScore = score }
                        else { away = name; awayScore = score }
                    }
                    val status = comp.optJSONObject("status") ?: JSONObject()
                    val state = status.optJSONObject("type")?.optString("state", "pre") ?: "pre"
                    val detail = status.optJSONObject("type")?.optString("shortDetail", "") ?: ""
                    out.add(Match(leagueName, date, home, away, homeScore, awayScore, state, detail))
                }
            } catch (e: Exception) {
                // satu liga rusak -> lewati, liga lain tetap tampil
            }
        }
        out.sortBy { it.date.time }
        return out
    }

    /** Serialisasi ringan daftar pertandingan ke JSON (untuk cache). */
    fun matchesToJson(list: List<Match>): String {
        val arr = JSONArray()
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        for (m in list) {
            val o = JSONObject()
            o.put("league", m.league); o.put("date", iso.format(m.date))
            o.put("home", m.home); o.put("away", m.away)
            o.put("hs", m.homeScore ?: ""); o.put("as", m.awayScore ?: "")
            o.put("state", m.state); o.put("detail", m.detail)
            arr.put(o)
        }
        return arr.toString()
    }

    fun matchesFromJson(json: String): List<Match> {
        val out = ArrayList<Match>()
        val iso = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US).apply {
            timeZone = TimeZone.getTimeZone("UTC")
        }
        try {
            val arr = JSONArray(json)
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                val date = try { iso.parse(o.optString("date", "")) } catch (e: Exception) { null } ?: continue
                out.add(Match(
                    o.optString("league", ""), date,
                    o.optString("home", "?"), o.optString("away", "?"),
                    o.optString("hs", "").ifEmpty { null },
                    o.optString("as", "").ifEmpty { null },
                    o.optString("state", "pre"), o.optString("detail", "")
                ))
            }
        } catch (e: Exception) { }
        return out
    }

    // ------------------------------------------------------------------ CUACA
    data class Weather(
        val temp: Double, val code: Int, val wind: Double, val humidity: Int,
        val condition: String, val hourlyTemps: List<Double>, val hourlyCodes: List<Int>
    )

    fun weatherCondition(code: Int): String = when (code) {
        0 -> "Cerah"
        1 -> "Cerah Berawan"
        2 -> "Berawan"
        3 -> "Mendung"
        45, 48 -> "Berkabut"
        51, 53, 55 -> "Gerimis"
        56, 57 -> "Gerimis Dingin"
        61 -> "Hujan Ringan"
        63 -> "Hujan"
        65 -> "Hujan Lebat"
        66, 67 -> "Hujan Es"
        71, 73, 75, 77 -> "Salju"
        80, 81, 82 -> "Hujan Deras"
        85, 86 -> "Hujan Salju"
        95 -> "Badai Petir"
        96, 99 -> "Badai Petir Es"
        else -> "Berawan"
    }

    fun fetchWeather(lat: Double, lon: Double): Weather? {
        val url = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,weather_code,wind_speed_10m,relative_humidity_2m" +
            "&hourly=temperature_2m,weather_code&timezone=Asia%2FJakarta&forecast_days=2"
        val json = httpGet(url) ?: return null
        return try {
            val root = JSONObject(json)
            val cur = root.getJSONObject("current")
            val code = cur.optInt("weather_code", 3)
            val hourly = root.optJSONObject("hourly")
            val temps = ArrayList<Double>(); val codes = ArrayList<Int>()
            hourly?.optJSONArray("temperature_2m")?.let { arr ->
                for (i in 0 until minOf(arr.length(), 24)) temps.add(arr.optDouble(i))
            }
            hourly?.optJSONArray("weather_code")?.let { arr ->
                for (i in 0 until minOf(arr.length(), 24)) codes.add(arr.optInt(i))
            }
            Weather(
                temp = cur.optDouble("temperature_2m", 0.0),
                code = code,
                wind = cur.optDouble("wind_speed_10m", 0.0),
                humidity = cur.optInt("relative_humidity_2m", 0),
                condition = weatherCondition(code),
                hourlyTemps = temps, hourlyCodes = codes
            )
        } catch (e: Exception) { null }
    }

    fun weatherToJson(w: Weather): String {
        val o = JSONObject()
        o.put("temp", w.temp); o.put("code", w.code); o.put("wind", w.wind)
        o.put("humidity", w.humidity)
        return o.toString()
    }

    fun weatherFromJson(json: String): Weather? {
        return try {
            val o = JSONObject(json)
            val code = o.optInt("code", 3)
            Weather(o.optDouble("temp", 0.0), code, o.optDouble("wind", 0.0),
                o.optInt("humidity", 0), weatherCondition(code), emptyList(), emptyList())
        } catch (e: Exception) { null }
    }

    /** Lokasi dari IP (ip-api.com, gratis tanpa key). */
    data class IpLocation(val city: String, val lat: Double, val lon: Double)
    fun fetchIpLocation(): IpLocation? {
        val json = httpGet("http://ip-api.com/json/?fields=status,city,lat,lon") ?: return null
        return try {
            val o = JSONObject(json)
            if (o.optString("status") != "success") return null
            IpLocation(o.optString("city", "Jakarta"), o.optDouble("lat"), o.optDouble("lon"))
        } catch (e: Exception) { null }
    }

    // ------------------------------------------------------------------ SHOLAT
    data class PrayerDay(
        val date: String, val subuh: String, val dzuhur: String,
        val ashar: String, val maghrib: String, val isya: String
    )

    /** Jadwal sebulan dari MyQuran (data Kemenag). Kembalikan jadwal hari ini. */
    fun fetchPrayerToday(cityId: Int): PrayerDay? {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        val year = cal.get(Calendar.YEAR)
        val month = cal.get(Calendar.MONTH) + 1
        val day = cal.get(Calendar.DAY_OF_MONTH)
        val json = httpGet("https://api.myquran.com/v2/sholat/jadwal/$cityId/$year/$month") ?: return null
        return try {
            val root = JSONObject(json)
            val jadwal = root.optJSONObject("data")?.optJSONArray("jadwal") ?: return null
            for (i in 0 until jadwal.length()) {
                val d = jadwal.getJSONObject(i)
                val tanggal = d.optString("tanggal", "")
                // Format MyQuran bervariasi: "Senin, 01/12/2026" atau "2026-12-01".
                val nums = Regex("(\\d+)").findAll(tanggal).map { it.value }.toList()
                val dayNum = when {
                    nums.size >= 3 && nums[0].length == 4 -> nums[2].toIntOrNull() // yyyy-MM-dd
                    nums.isNotEmpty() -> nums[0].toIntOrNull() // dd/MM/yyyy
                    else -> null
                }
                if (dayNum == day) {
                    return PrayerDay(tanggal, d.optString("subuh"), d.optString("dzuhur"),
                        d.optString("ashar"), d.optString("maghrib"), d.optString("isya"))
                }
            }
            null
        } catch (e: Exception) { null }
    }

    fun prayerToJson(p: PrayerDay): String {
        val o = JSONObject()
        o.put("date", p.date); o.put("subuh", p.subuh); o.put("dzuhur", p.dzuhur)
        o.put("ashar", p.ashar); o.put("maghrib", p.maghrib); o.put("isya", p.isya)
        return o.toString()
    }

    fun prayerFromJson(json: String): PrayerDay? {
        return try {
            val o = JSONObject(json)
            PrayerDay(o.optString("date"), o.optString("subuh"), o.optString("dzuhur"),
                o.optString("ashar"), o.optString("maghrib"), o.optString("isya"))
        } catch (e: Exception) { null }
    }

    /** Daftar kota MyQuran (id + nama). */
    data class MyQuranCity(val id: Int, val name: String)
    fun fetchCityList(): List<MyQuranCity> {
        val json = httpGet("https://api.myquran.com/v2/sholat/kota/semua") ?: return emptyList()
        val out = ArrayList<MyQuranCity>()
        try {
            val arr = JSONObject(json).optJSONArray("data") ?: return out
            for (i in 0 until arr.length()) {
                val o = arr.getJSONObject(i)
                out.add(MyQuranCity(o.optInt("id"), o.optString("lokasi", "")))
            }
        } catch (e: Exception) { }
        return out
    }

    // ------------------------------------------------------------------ UMUM
    /** Apakah dua tanggal kalender sama hari (WIB)? */
    fun isTomorrow(date: Date): Boolean {
        val cal = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        cal.add(Calendar.DAY_OF_YEAR, 1)
        val tmr = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        tmr.time = date
        return cal.get(Calendar.YEAR) == tmr.get(Calendar.YEAR) &&
            cal.get(Calendar.DAY_OF_YEAR) == tmr.get(Calendar.DAY_OF_YEAR)
    }

    fun isToday(date: Date): Boolean {
        val now = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        val c = Calendar.getInstance(TimeZone.getTimeZone("Asia/Jakarta"))
        c.time = date
        return now.get(Calendar.YEAR) == c.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == c.get(Calendar.DAY_OF_YEAR)
    }

    val WIB: TimeZone = TimeZone.getTimeZone("Asia/Jakarta")
}
