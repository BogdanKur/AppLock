package com.phonelocksoft.applock.fragments

import android.animation.ObjectAnimator
import android.app.AppOpsManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.recyclerview.widget.RecyclerView
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.activities.PermissionHintActivity
import com.phonelocksoft.applock.adapters.AppListAdapter
import com.phonelocksoft.applock.databinding.FragmentAppListBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.AppsType
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.utils.AutoStartHelper
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.openUrl
import com.phonelocksoft.applock.utils.setupBottomNavigation
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject


@AndroidEntryPoint
class AppListFragment : Fragment() {
    private lateinit var binding: FragmentAppListBinding
    private lateinit var permissionPrefs: SharedPreferences

    private var appsType = AppsType.ALL
    private var adapter: AppListAdapter? = null

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceManager: ServiceManager

    @Inject
    lateinit var serviceConfig: ServiceConfig

    private val model: MainViewModel by activityViewModels()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentAppListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        setupTabs()
        setupBottomNavigation(binding.bottomNavigation)

        binding.searchEdittext.addTextChangedListener {
            updateList()
        }

        model.packagesList.observe(viewLifecycleOwner) { apps ->
            viewLifecycleOwner.lifecycleScope.launch {
                val selectedApps = localDatabase.getLockedApps()
                adapter = AppListAdapter(apps, selectedApps, model.packagesIcons)
                adapter!!.appsType = appsType
                adapter!!.loadPackages()

                adapter!!.setOnPackageChanged {
                    localDatabase.setLockedApps(it)
                }
                binding.appsRecycler.setItemViewCacheSize(apps.size)
                binding.appsRecycler.setHasFixedSize(true)
                binding.appsRecycler.isDrawingCacheEnabled = true
                binding.appsRecycler.drawingCacheQuality = RecyclerView.DRAWING_CACHE_QUALITY_HIGH
                binding.appsRecycler.adapter = adapter!!
                binding.noAppsLayout.isVisible = adapter!!.filteredPackages.isEmpty()
            }
        }

        binding.activateText.setOnClickListener {
            localDatabase.setAppActivated(true)
            updateAppStatus()
            (requireActivity() as MainActivity).showNotification(getString(R.string.app_lock_activated))
        }
        binding.appSwitch.setOnClickListener {
            localDatabase.setAppActivated(!localDatabase.isAppActivated())
            updateAppStatus()
        }
        updateAppStatus()

        binding.icMenu.setOnClickListener {
            binding.content.openDrawer(GravityCompat.START)
        }

        setupNavDrawer()
    }

    private fun setupNavDrawer() {
        with(binding.navigationView) {
            val packageName = requireContext().packageName
            icArrowBack.setOnClickListener {
                binding.content.closeDrawer(GravityCompat.START)
            }
            rateLayout.setOnClickListener {
                try {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("market://details?id=$packageName")
                        )
                    )
                } catch (e: ActivityNotFoundException) {
                    startActivity(
                        Intent(
                            Intent.ACTION_VIEW,
                            Uri.parse("https://play.google.com/store/apps/details?id=$packageName")
                        )
                    )
                }
            }
            shareLayout.setOnClickListener {
                val sendIntent: Intent = Intent().apply {
                    action = Intent.ACTION_SEND
                    putExtra(
                        Intent.EXTRA_TEXT,
                        "https://play.google.com/store/apps/details?id=$packageName"
                    )
                    type = "text/plain"
                }
                val shareIntent = Intent.createChooser(sendIntent, null)
                startActivity(shareIntent)
            }
            policyLayout.setOnClickListener {
                requireContext().openUrl("https://docs.google.com/document/d/12gmVufDq9s6avdBMglprASN_vgh29y6h9mgUuNp_cEU/edit?usp=sharing")
            }
            agreementLayout.setOnClickListener {
                requireContext().openUrl("https://docs.google.com/document/d/1lyMHXwb_f3PZd_mH-cTVgQ7O0bb5bFAS4CFSlhqRuK8/edit?usp=sharing")
            }

            val versionName: String = try {
                val pInfo: PackageInfo =
                    requireContext().packageManager.getPackageInfo(packageName, 0)
                pInfo.versionName
            } catch (e: PackageManager.NameNotFoundException) {
                e.printStackTrace()
                ""
            }
            versionText.text = "Version $versionName"
        }
    }

    private fun updateAppStatus() {
        if (localDatabase.isAppActivated()) {
            serviceManager.startService()
        } else {
            serviceManager.stopService()
        }
        binding.appInactiveCard.isVisible = !localDatabase.isAppActivated()
        binding.appSwitch.setImageResource(if (localDatabase.isAppActivated()) R.drawable.ic_switch_active else R.drawable.ic_switch_inactive)
        binding.mainContent.isVisible = localDatabase.isAppActivated()
    }

    private fun updateList() {
        viewLifecycleOwner.lifecycleScope.launch {
            adapter?.appsType = appsType
            adapter?.textFilter = binding.searchEdittext.text.toString()
            adapter?.loadPackages()
            adapter?.notifyDataSetChanged()
            binding.noAppsLayout.isVisible = adapter == null || adapter!!.filteredPackages.isEmpty()
        }
    }

    private fun setupTabs() {
        binding.appsAllBtn.setOnClickListener {
            appsType = AppsType.ALL
            updateTabs()
            updateList()
        }
        binding.appsLockedBtn.setOnClickListener {
            appsType = AppsType.LOCKED
            updateTabs()
            updateList()
        }
        binding.appsUnlockedBtn.setOnClickListener {
            appsType = AppsType.UNLOCKED
            updateTabs()
            updateList()
        }
    }

    private fun updateTabs() {
        TransitionManager.beginDelayedTransition(binding.tabView, AutoTransition())
        binding.appsAllText.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (appsType == AppsType.ALL) R.color.primary else R.color.inactive_tab_text
            )
        )
        binding.appsAllLine.isVisible = appsType == AppsType.ALL

        binding.appsLockedText.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (appsType == AppsType.LOCKED) R.color.primary else R.color.inactive_tab_text
            )
        )
        binding.appsLockedLine.isVisible = appsType == AppsType.LOCKED

        binding.appsUnlockedText.setTextColor(
            ContextCompat.getColor(
                requireContext(),
                if (appsType == AppsType.UNLOCKED) R.color.primary else R.color.inactive_tab_text
            )
        )
        binding.appsUnlockedLine.isVisible = appsType == AppsType.UNLOCKED

        val scrollDuration = 500L
        when (appsType) {
            AppsType.ALL -> {
                ObjectAnimator.ofInt(binding.tabView, "scrollX", 0).setDuration(scrollDuration)
                    .start()
            }
            AppsType.LOCKED -> {
                ObjectAnimator.ofInt(
                    binding.tabView,
                    "scrollX",
                    binding.appsLockedBtn.x.toInt() - (binding.tabView.width - binding.appsLockedBtn.x.toInt()) / 2
                ).setDuration(scrollDuration)
                    .start()
            }
            AppsType.UNLOCKED -> {
                ObjectAnimator.ofInt(
                    binding.tabView,
                    "scrollX",
                    binding.appsUnlockedBtn.x.toInt() - (binding.tabView.width - binding.appsUnlockedBtn.x.toInt()) / 2
                ).setDuration(scrollDuration)
                    .start()
            }
        }
    }

    override fun onResume() {
        super.onResume()
        checkPermissions()
    }

    private fun checkPermissions() {
        permissionPrefs =
            requireContext().getSharedPreferences("permissionPrefs", Context.MODE_PRIVATE)
        val activeSwitch = R.drawable.ic_switch_active
        val inactiveSwitch = R.drawable.ic_switch_inactive

        binding.alertWindowSwitch.setImageResource(if (isPermission3Enabled(requireContext())) activeSwitch else inactiveSwitch)
        if (!isPermission3Enabled(requireContext())) {
            binding.alertWindowPermissionLayout.setOnClickListener {
                (requireActivity() as MainActivity).showToastHint(getString(R.string.scroll_and_enable))
                (requireActivity() as MainActivity).waitForPermission {
                    return@waitForPermission isPermission3Enabled(it)
                }
                val intent = Intent(
                    Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                )
                serviceConfig.allowedAll = true
                startActivityForResult(intent, 0)
                startActivity(Intent(requireContext(), PermissionHintActivity::class.java))
            }
        } else {
            binding.alertWindowPermissionLayout.setOnClickListener(null)
        }

        binding.usageStatsSwitch.setImageResource(if (isPermission1Enabled(requireContext())) activeSwitch else inactiveSwitch)
        if (!isPermission1Enabled(requireContext())) {
            binding.usageStatsPermissionLayout.setOnClickListener {
                (requireActivity() as MainActivity).showToastHint(getString(R.string.give_data_access_permission))
                (requireActivity() as MainActivity).waitForPermission {
                    return@waitForPermission isPermission1Enabled(it)
                }
                val intent = Intent(
                    Settings.ACTION_USAGE_ACCESS_SETTINGS,
                    Uri.parse("package:${requireContext().packageName}")
                )
                serviceConfig.allowedAll = true
                startActivityForResult(intent, 0)
            }
        } else {
            binding.usageStatsPermissionLayout.setOnClickListener(null)
        }

        binding.autostartSwitch.setImageResource(if (isPermission5Enabled()) activeSwitch else inactiveSwitch)
        if (!isPermission5Enabled()) {
            binding.autostartPermissionLayout.setOnClickListener {
                permissionPrefs.edit { putBoolean("autoStartSet", true) }
                val helper = AutoStartHelper.getInstance()
                helper.getAutoStartPermission(requireContext(), false)

                if (helper.readyIntent != null) {
                    serviceConfig.allowedAll = true
                    helper.getAutoStartPermission(requireContext(), true)
                } else {
                    checkPermissions()
                }
            }
        } else {
            binding.autostartPermissionLayout.setOnClickListener(null)
        }

        binding.optimizationSwitch.setImageResource(if (isPermission4Enabled()) activeSwitch else inactiveSwitch)
        if (!isPermission4Enabled()) {
            binding.optimizationPermissionLayout.setOnClickListener {
                permissionPrefs.edit { putBoolean("optimizationSet", true) }
                val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                intent.data = Uri.parse("package:${requireContext().packageName}")
                intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                serviceConfig.allowedAll = true
                startActivity(intent)
            }
        } else {
            binding.optimizationPermissionLayout.setOnClickListener(null)
        }

        val nowVisible = !isPermission1Enabled(requireContext())
                || !isPermission3Enabled(requireContext())
                || !isPermission4Enabled()
                || !isPermission5Enabled()

        if (!nowVisible && binding.permissionsLayout.isVisible) {
            if (!localDatabase.isAppActivated()) {
                binding.appSwitch.performClick()
            }

            if (localDatabase.isFirstStart()) {
                localDatabase.setFirstStart()

                binding.recommendAppsLockedLayout.isVisible = true
                binding.recommendOkBtn.setOnClickListener {
                    binding.recommendAppsLockedLayout.isVisible = false
                }
            }
        }
        binding.permissionsLayout.isVisible = nowVisible
    }

    private fun isPermission1Enabled(context: Context): Boolean {
        return try {
            val packageManager = context.packageManager
            val applicationInfo = packageManager.getApplicationInfo(context.packageName, 0)
            val appOpsManager =
                context.getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
            val mode = appOpsManager.checkOpNoThrow(
                AppOpsManager.OPSTR_GET_USAGE_STATS,
                applicationInfo.uid,
                applicationInfo.packageName
            )
            mode == AppOpsManager.MODE_ALLOWED
        } catch (e: PackageManager.NameNotFoundException) {
            false
        }
    }

    private fun isPermission3Enabled(context: Context): Boolean = Settings.canDrawOverlays(context)

    private fun isPermission4Enabled(): Boolean {
        return permissionPrefs.getBoolean("optimizationSet", false)
    }

    private fun isPermission5Enabled() = permissionPrefs.getBoolean("autoStartSet", false)
}