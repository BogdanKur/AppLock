package com.phonelocksoft.applock

import android.content.Context
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.phonelocksoft.applock.adapters.AppListAdapter
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor() : ViewModel() {
    private val TAG = "MainViewModel"

    val packagesList = MutableLiveData<List<Pair<String, String>>>()
    val packagesIcons = hashMapOf<String, Bitmap>()
    var lockedPackage = ""

    fun loadApps(context: Context) {
        viewModelScope.launch {
            Log.d(TAG, "loadApps: START")
            withContext(Dispatchers.Default) {
                val apps = context.packageManager.getInstalledPackages(PackageManager.GET_META_DATA)
                    .map {
                        it.applicationInfo.packageName!!
                    }.filter {
                        it != context.packageName && context.packageManager.getLaunchIntentForPackage(it) != null
                    }
                Log.d(TAG, "loadApps: packages")

                apps.forEach {
                    val drawable = context.packageManager.getApplicationIcon(it)
                    val bitmap = AppListAdapter.drawableToBitmap(drawable)
                    packagesIcons[it] = bitmap
                }
                Log.d(TAG, "loadApps: icons")

                packagesList.postValue(apps.map {
                    val ai = context.packageManager.getApplicationInfo(it, 0)
                    Pair(it, context.packageManager.getApplicationLabel(ai).toString())
                }.filter {
                    !it.second.startsWith("com.") && !it.second.startsWith("android.")
                })
                Log.d(TAG, "loadApps: names")
            }
            Log.d(TAG, "loadApps: STOP")
        }
    }
}