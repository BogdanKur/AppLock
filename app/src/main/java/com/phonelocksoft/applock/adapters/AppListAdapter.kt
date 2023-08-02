package com.phonelocksoft.applock.adapters

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.graphics.drawable.Drawable
import android.util.Log
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import com.bumptech.glide.Glide
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.databinding.ItemAppBinding
import com.phonelocksoft.applock.model.AppsType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class AppListAdapter(
    private val allPackages: List<Pair<String, String>>,
    private val selectedPackages: List<String>
) : RecyclerView.Adapter<AppListAdapter.ViewHolder>() {
    private val TAG = "AppListAdapter"

    class ViewHolder(val view: ItemAppBinding) : RecyclerView.ViewHolder(view.root)

    var appsType = AppsType.ALL
    var textFilter = ""

    private val checkedList = selectedPackages.toMutableSet()
    lateinit var filteredPackages: List<Pair<String, String>>

    suspend fun loadPackages() {
        withContext(Dispatchers.IO) {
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
        Log.d(TAG, "onBindViewHolder: $position")
        try {
            val view = holder.view
            val app = filteredPackages[position]

            val name = app.second

            CoroutineScope(Dispatchers.IO).launch {
                try {
                    val bitmap = getIcon(view.root.context, app.first)
                    withContext(Dispatchers.Main) {
                        try {
                            Glide.with(view.logo)
                                .load(bitmap)
                                .into(view.logo)
                        } catch (e: Exception) {
                            e.printStackTrace()
                        }
                    }
                } catch (e: Exception) {
                    e.printStackTrace()
                }
            }

            view.text.text = name

            Glide.with(view.lockImage)
                .load(if (checkedList.contains(app.first)) R.drawable.ic_app_locked else R.drawable.ic_app_not_locked)
                .into(view.lockImage)

            view.card.setOnClickListener {
                if (!checkedList.contains(app.first)) {
                    checkedList.add(app.first)
                } else {
                    checkedList.remove(app.first)
                }
                listener(checkedList.toList())

                Glide.with(view.lockImage)
                    .load(if (checkedList.contains(app.first)) R.drawable.ic_app_locked else R.drawable.ic_app_not_locked)
                    .into(view.lockImage)
            }
        } catch (e: Exception) {
            e.printStackTrace()
        }
    }

    override fun getItemCount() = filteredPackages.size

    private fun getIcon(context: Context, it: String): Bitmap {
        val drawable = context.packageManager.getApplicationIcon(it)
        return drawableToBitmap(drawable)
    }

    companion object {
        fun drawableToBitmap(drawable: Drawable): Bitmap {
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
    }
}