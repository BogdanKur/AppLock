package com.phonelocksoft.applock.adapters

import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ItemAppBinding
import com.phonelocksoft.applock.model.AppsType
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class AppListAdapter(
    private val packages: List<String>,
    private val selectedPackages: List<String>,
    private val packageManager: PackageManager
) : RecyclerView.Adapter<AppListAdapter.ViewHolder>() {
    class ViewHolder(val view: ItemAppBinding) : RecyclerView.ViewHolder(view.root)

    var appsType = AppsType.ALL
    var textFilter = ""

    private val checkedList = selectedPackages.toMutableSet()
    private lateinit var allPackages: List<Pair<String, String>>
    lateinit var filteredPackages: List<Pair<String, String>>

    suspend fun loadPackages() {
        withContext(Dispatchers.IO) {
            if (!this@AppListAdapter::allPackages.isInitialized) {
                allPackages = packages.sortedByPackage()
            }
            filteredPackages =
                allPackages.filter {
                    (appsType == AppsType.ALL || appsType == AppsType.LOCKED && it.first in checkedList || appsType == AppsType.UNLOCKED && it.first !in checkedList)
                            && (textFilter.isEmpty() || textFilter.lowercase() in it.second.lowercase())
                }.sortedWith(compareBy({ it.first !in checkedList }, { it.second }))
        }
    }

    private var listener: (List<String>) -> Unit = { _ ->

    }

    fun setOnPackageChanged(body: (List<String>) -> Unit) {
        listener = body
    }

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        val view = ItemAppBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        return ViewHolder(view)
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        try {
            val view = holder.view
            val app = filteredPackages[position]

            val context = holder.view.root.context
            val drawable = context.packageManager.getApplicationIcon(app.first)
            val name = app.second

            view.logo.setImageBitmap(drawableToBitmap(drawable))
            view.text.text = name
            view.lockImage.setImageResource(if (checkedList.contains(app.first)) R.drawable.ic_app_locked else R.drawable.ic_app_not_locked)
            view.card.setOnClickListener {
                if (!checkedList.contains(app.first)) {
                    checkedList.add(app.first)
                } else {
                    checkedList.remove(app.first)
                }
                listener(checkedList.toList())
                view.lockImage.setImageResource(if (checkedList.contains(app.first)) R.drawable.ic_app_locked else R.drawable.ic_app_not_locked)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getItemCount() = filteredPackages.size

    private fun drawableToBitmap(drawable: Drawable): Bitmap? {
        if (drawable is BitmapDrawable) {
            if (drawable.bitmap != null) {
                return drawable.bitmap
            }
        }
        val bitmap = if (drawable.intrinsicWidth <= 0 || drawable.intrinsicHeight <= 0) {
            Bitmap.createBitmap(
                1,
                1,
                Bitmap.Config.ARGB_8888
            )
        } else {
            Bitmap.createBitmap(
                drawable.intrinsicWidth,
                drawable.intrinsicHeight,
                Bitmap.Config.ARGB_8888
            )
        }
        val canvas = Canvas(bitmap)
        drawable.setBounds(0, 0, canvas.width, canvas.height)
        drawable.draw(canvas)
        return bitmap
    }

    private fun List<String>.sortedByPackage(): List<Pair<String, String>> {
        return map {
            val ai = packageManager.getApplicationInfo(it, 0)
            Pair(it, packageManager.getApplicationLabel(ai).toString())
        }
    }
}