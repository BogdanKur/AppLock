package com.phonelocksoft.applock.adapters

import android.graphics.Bitmap
import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.core.view.isVisible
import androidx.recyclerview.widget.RecyclerView
import com.phonelocksoft.applock.databinding.ItemAppsPagerBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.AppsType
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class AppTypeAdapter(
    private val allPackages: List<Pair<String, String>>,
    private val localDatabase: LocalDatabase,
    private val fake: Boolean = false,
    private val onLockClicked: () -> Unit = {}
) : RecyclerView.Adapter<AppTypeAdapter.ViewHolder>() {
    class ViewHolder(val binding: ItemAppsPagerBinding) : RecyclerView.ViewHolder(binding.root)

    var textFilter = ""
    var appsChanged = false

    override fun onCreateViewHolder(parent: ViewGroup, viewType: Int): ViewHolder {
        return ViewHolder(
            ItemAppsPagerBinding.inflate(LayoutInflater.from(parent.context), parent, false)
        )
    }

    override fun onBindViewHolder(holder: ViewHolder, position: Int) {
        if (fake) {
            holder.binding.root.isVisible = false
            return
        }
        val binding = holder.binding
        when (position) {
            0 -> {
                val selectedApps = localDatabase.getLockedApps()
                val adapter = AppListAdapter(allPackages, selectedApps)
                adapter.textFilter = textFilter
                adapter.appsType = AppsType.ALL
                CoroutineScope(Dispatchers.Main).launch {
                    adapter.loadPackages()
                    adapter.setOnPackageChanged {
                        localDatabase.setLockedApps(it)
                        appsChanged = true
                        onLockClicked()
                        notifyItemChanged(1)
                        notifyItemChanged(2)
                    }
                    binding.appsRecycler.setHasFixedSize(true)
                    binding.appsRecycler.setItemViewCacheSize(allPackages.size)
                    binding.appsRecycler.isDrawingCacheEnabled = true
                    binding.appsRecycler.drawingCacheQuality =
                        RecyclerView.DRAWING_CACHE_QUALITY_HIGH
                    binding.appsRecycler.adapter = adapter
                    binding.noAppsLayout.isVisible = adapter.filteredPackages.isEmpty()
                }
            }
            1 -> {
                val selectedApps = localDatabase.getLockedApps()
                val adapter = AppListAdapter(allPackages, selectedApps)
                adapter.textFilter = textFilter
                adapter.appsType = AppsType.LOCKED
                CoroutineScope(Dispatchers.Main).launch {
                    adapter.loadPackages()
                    adapter.setOnPackageChanged {
                        localDatabase.setLockedApps(it)
                        appsChanged = true
                        onLockClicked()
                        notifyItemChanged(0)
                        notifyItemChanged(2)
                    }
                    binding.appsRecycler.setHasFixedSize(true)
                    binding.appsRecycler.setItemViewCacheSize(allPackages.size)
                    binding.appsRecycler.isDrawingCacheEnabled = true
                    binding.appsRecycler.drawingCacheQuality =
                        RecyclerView.DRAWING_CACHE_QUALITY_HIGH
                    binding.appsRecycler.adapter = adapter
                    binding.noAppsLayout.isVisible = adapter.filteredPackages.isEmpty()
                }
            }
            2 -> {
                val selectedApps = localDatabase.getLockedApps()
                val adapter = AppListAdapter(allPackages, selectedApps)
                adapter.textFilter = textFilter
                adapter.appsType = AppsType.UNLOCKED
                CoroutineScope(Dispatchers.Main).launch {
                    adapter.loadPackages()
                    adapter.setOnPackageChanged {
                        localDatabase.setLockedApps(it)
                        appsChanged = true
                        onLockClicked()
                        notifyItemChanged(0)
                        notifyItemChanged(1)
                    }
                    binding.appsRecycler.setHasFixedSize(true)
                    binding.appsRecycler.setItemViewCacheSize(allPackages.size)
                    binding.appsRecycler.isDrawingCacheEnabled = true
                    binding.appsRecycler.drawingCacheQuality =
                        RecyclerView.DRAWING_CACHE_QUALITY_HIGH
                    binding.appsRecycler.adapter = adapter
                    binding.noAppsLayout.isVisible = adapter.filteredPackages.isEmpty()
                }
            }
        }
    }

    override fun getItemCount(): Int = 3
}