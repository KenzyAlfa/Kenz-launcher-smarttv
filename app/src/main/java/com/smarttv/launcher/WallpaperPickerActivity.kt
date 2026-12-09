package com.smarttv.launcher

import android.app.Activity
import android.content.Intent
import android.graphics.BitmapFactory
import android.graphics.Color
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.BaseAdapter
import android.widget.GridView
import android.widget.ImageView
import android.widget.TextView
import android.widget.Toast
import java.io.File
import java.io.FileOutputStream

/** Pilih wallpaper: 5 bawaan (Dragon Ball GT) atau dari galeri (Storage Access Framework). */
class WallpaperPickerActivity : Activity() {

    companion object {
        private const val REQ_GALLERY = 1001
        val BUILTIN = arrayOf(
            "Goku SSJ2" to "wallpapers/goku_ssj2.webp",
            "Goku SSJ3" to "wallpapers/goku_ssj3.webp",
            "Goku SSJ4" to "wallpapers/goku_ssj4.webp",
            "Super Vegeta" to "wallpapers/super_vegeta.webp",
            "Vegeta SSJ4" to "wallpapers/vegeta_ssj4.webp"
        )
    }

    private lateinit var grid: GridView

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
        setContentView(R.layout.activity_wallpaper)
        findViewById<TextView>(R.id.picker_title).text = "Pilih Wallpaper"
        grid = findViewById(R.id.wallpaper_grid)
        grid.adapter = WallpaperAdapter()
        grid.setOnItemClickListener { _, _, pos, _ ->
            if (pos == BUILTIN.size) {
                // Tile terakhir: dari galeri
                val i = Intent(Intent.ACTION_OPEN_DOCUMENT).apply {
                    addCategory(Intent.CATEGORY_OPENABLE)
                    type = "image/*"
                }
                startActivityForResult(i, REQ_GALLERY)
            } else {
                Prefs.wallpaper = "builtin:$pos"
                Toast.makeText(this, "Wallpaper: ${BUILTIN[pos].first}", Toast.LENGTH_SHORT).show()
                finish()
            }
        }
    }

    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        if (requestCode == REQ_GALLERY && resultCode == RESULT_OK) {
            val uri = data?.data ?: return
            try {
                // Salin ke penyimpanan internal agar tetap ada walau izin URI hilang
                contentResolver.openInputStream(uri)?.use { input ->
                    FileOutputStream(File(filesDir, "wallpaper_custom.webp")).use { out ->
                        input.copyTo(out)
                    }
                }
                Prefs.wallpaper = "custom"
                Toast.makeText(this, "Wallpaper dari galeri diterapkan", Toast.LENGTH_SHORT).show()
                finish()
            } catch (e: Exception) {
                Toast.makeText(this, "Gagal membaca gambar", Toast.LENGTH_SHORT).show()
            }
        }
    }

    private inner class WallpaperAdapter : BaseAdapter() {
        override fun getCount() = BUILTIN.size + 1
        override fun getItem(p: Int) = p
        override fun getItemId(p: Int) = p.toLong()
        override fun getView(pos: Int, convertView: View?, parent: ViewGroup?): View {
            val v = convertView ?: layoutInflater.inflate(R.layout.item_wallpaper, parent, false)
            val img = v.findViewById<ImageView>(R.id.wp_image)
            val label = v.findViewById<TextView>(R.id.wp_label)
            if (pos < BUILTIN.size) {
                label.text = BUILTIN[pos].first
                try {
                    assets.open(BUILTIN[pos].second).use {
                        val opts = BitmapFactory.Options().apply { inSampleSize = 4 }
                        img.setImageBitmap(BitmapFactory.decodeStream(it, null, opts))
                    }
                } catch (e: Exception) {
                    img.setImageResource(R.drawable.wallpaper_fallback)
                }
                val selected = Prefs.wallpaper == "builtin:$pos"
                v.setBackgroundResource(if (selected) R.drawable.focus_ring else 0)
            } else {
                label.text = "Dari Galeri…"
                img.setImageResource(R.drawable.ic_gallery)
                v.setBackgroundResource(if (Prefs.wallpaper == "custom") R.drawable.focus_ring else 0)
            }
            return v
        }
    }
}
