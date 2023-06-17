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
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.GravityCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.activities.PermissionHintActivity
import com.phonelocksoft.applock.activities.XiaomiOverlayHintActivity
import com.phonelocksoft.applock.adapters.AppTypeAdapter
import com.phonelocksoft.applock.databinding.FragmentAppListBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.AppsType
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.utils.*
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject


@AndroidEntryPoint
class AppListFragment : Fragment() {
    private lateinit var binding: FragmentAppListBinding
    private lateinit var permissionPrefs: SharedPreferences

    private var appsType = AppsType.ALL
    private var adapter: AppTypeAdapter? = null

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

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        requireActivity().window.statusBarColor = Color.TRANSPARENT
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        findFragmentNavigator().rootFragments =
            listOf(AppListFragment::class.java.name, SettingsFragment::class.java.name)
        requireActivity().window.statusBarColor = Color.TRANSPARENT

        binding.drawerContent.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            )
            insets
        }

        binding.navigationView.arrowContainer.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top
            )
            insets
        }

        binding.navigationView.versionText.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.bottomNavigation.contentLayout.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.recommendAppsLockedLayout.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }
        binding.permissionsLayout.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        setupTabs()
        setupBottomNavigation(binding.bottomNavigation)

        binding.searchEdittext.addTextChangedListener {
            updateList()
        }

        adapter = AppTypeAdapter(emptyList(), localDatabase, true)
        binding.appsPager.adapter = adapter
        TabLayoutMediator(binding.tabView, binding.appsPager) { tab, position ->
            tab.text = when (position) {
                0 -> getString(R.string.apps_all)
                1 -> getString(R.string.apps_locked)
                else -> getString(R.string.apps_unlocked)
            }
        }.attach()

        model.packagesList.observe(viewLifecycleOwner) { apps ->
            adapter = AppTypeAdapter(apps, localDatabase)
            binding.appsPager.adapter = adapter
            binding.appsPager.registerOnPageChangeCallback(object : OnPageChangeCallback() {
                override fun onPageSelected(position: Int) {
                    super.onPageSelected(position)
                    if (adapter!!.appsChanged) {
                        if (position == 0) {
                            adapter!!.notifyItemChanged(1)
                            adapter!!.notifyItemChanged(2)
                        }
                        if (position == 1) {
                            adapter!!.notifyItemChanged(0)
                            adapter!!.notifyItemChanged(2)
                        }
                        if (position == 2) {
                            adapter!!.notifyItemChanged(0)
                            adapter!!.notifyItemChanged(1)
                        }
                        adapter!!.appsChanged = false
                    }
                }
            })
        }

        binding.activateText.setOnClickListener {
            localDatabase.setAppActivated(true)
            updateAppStatus()
            (requireActivity() as MainActivity).showNotification(
                getString(R.string.app_lock_activated),
                true
            )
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
        binding.appSwitch.isChecked = localDatabase.isAppActivated()
        binding.mainContent.isVisible = localDatabase.isAppActivated()
    }

    private fun updateList() {
        viewLifecycleOwner.lifecycleScope.launch {
            adapter?.textFilter = binding.searchEdittext.text.toString()
            adapter?.notifyDataSetChanged()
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

        if (binding.permissionsLayout.isVisible && isPermission3Enabled(requireContext()) && !binding.alertWindowSwitch.isChecked) {
            Firebase.analytics.logEvent("ekran_posle_vydachi_prav_1", null)
            Log.d("Analytics", "Log event: ekran_posle_vydachi_prav_1")
        }

        binding.alertWindowSwitch.isChecked = isPermission3Enabled(requireContext())
        if (!isPermission3Enabled(requireContext())) {
            binding.alertWindowPermissionLayout.setOnClickListener {
                (requireActivity() as MainActivity).waitForPermission {
                    return@waitForPermission isPermission3Enabled(it)
                }

                try {
                    val intent = Intent("miui.intent.action.APP_PERM_EDITOR")
                    intent.setClassName(
                        "com.miui.securitycenter",
                        "com.miui.permcenter.permissions.PermissionsEditorActivity"
                    )
                    intent.putExtra("extra_pkgname", requireContext().packageName)

                    serviceConfig.allowedAll = true
                    serviceConfig.permissionScreenMain = true
                    startActivity(intent)
                    startActivity(
                        Intent(
                            requireContext(),
                            XiaomiOverlayHintActivity::class.java
                        ).apply {
                            flags = Intent.FLAG_ACTIVITY_NO_ANIMATION
                        })
                } catch (e: Exception) {
                    (requireActivity() as MainActivity).showToastHint(getString(R.string.scroll_and_enable))
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION
                    )
                    serviceConfig.allowedAll = true
                    serviceConfig.permissionScreenMain = true
                    startActivity(intent)
                    startActivity(
                        Intent(
                            requireContext(),
                            PermissionHintActivity::class.java
                        ).apply {
                            flags = Intent.FLAG_ACTIVITY_NO_ANIMATION
                        })
                }
            }
        } else {
            binding.alertWindowPermissionLayout.setOnClickListener(null)
        }

        if (binding.permissionsLayout.isVisible && isPermission1Enabled(requireContext()) && !binding.usageStatsSwitch.isChecked) {
            Firebase.analytics.logEvent("ekran_posle_vydachi_prav_2", null)
            Log.d("Analytics", "Log event: ekran_posle_vydachi_prav_2")
        }

        binding.usageStatsSwitch.isChecked = isPermission1Enabled(requireContext())
        if (!isPermission1Enabled(requireContext())) {
            binding.usageStatsPermissionLayout.setOnClickListener {
                (requireActivity() as MainActivity).showToastHint(getString(R.string.give_data_access_permission))
                (requireActivity() as MainActivity).waitForPermission {
                    return@waitForPermission isPermission1Enabled(it)
                }
                val intent = Intent(
                    Settings.ACTION_USAGE_ACCESS_SETTINGS
                )
                serviceConfig.allowedAll = true
                serviceConfig.permissionScreenMain = true
                startActivity(intent)
                startActivity(Intent(requireContext(), PermissionHintActivity::class.java).apply {
                    flags = Intent.FLAG_ACTIVITY_NO_ANIMATION
                })
            }
        } else {
            binding.usageStatsPermissionLayout.setOnClickListener(null)
        }

        if (binding.permissionsLayout.isVisible && isPermission4Enabled() && !binding.optimizationSwitch.isChecked) {
            Firebase.analytics.logEvent("ekran_posle_vydachi_prav_3", null)
            Log.d("Analytics", "Log event: ekran_posle_vydachi_prav_3")
        }

        binding.optimizationSwitch.isChecked = isPermission4Enabled()
        if (!isPermission4Enabled()) {
            binding.optimizationPermissionLayout.setOnClickListener {
                permissionPrefs.edit { putBoolean("optimizationSet", true) }
                try {
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    intent.data = Uri.parse("package:${requireContext().packageName}")
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    serviceConfig.allowedAll = true
                    serviceConfig.permissionScreenMain = true
                    startActivity(intent)
                } catch (e: Exception) {
                    checkPermissions()
                }
            }
        } else {
            binding.optimizationPermissionLayout.setOnClickListener(null)
        }

        if (binding.permissionsLayout.isVisible && isPermission5Enabled() && !binding.autostartSwitch.isChecked) {
            Firebase.analytics.logEvent("ekran_posle_vydachi_prav_4", null)
            Log.d("Analytics", "Log event: ekran_posle_vydachi_prav_4")
        }

        binding.autostartSwitch.isChecked = isPermission5Enabled()
        if (!isPermission5Enabled()) {
            binding.autostartPermissionLayout.setOnClickListener {
                permissionPrefs.edit { putBoolean("autoStartSet", true) }
                val helper = AutoStartHelper.getInstance()
                helper.getAutoStartPermission(requireContext(), false)

                if (helper.readyIntent != null) {
                    serviceConfig.allowedAll = true
                    serviceConfig.permissionScreenMain = true
                    helper.getAutoStartPermission(requireContext(), true)
                } else {
                    checkPermissions()
                }
            }
        } else {
            binding.autostartPermissionLayout.setOnClickListener(null)
        }

        val nowVisible = !isPermission1Enabled(requireContext())
                || !isPermission3Enabled(requireContext())
                || !isPermission4Enabled() && localDatabase.isFirstStart()
                || !isPermission5Enabled() && localDatabase.isFirstStart()

        if (!nowVisible && binding.permissionsLayout.isVisible) {
            if (!localDatabase.isAppActivated()) {
                binding.appSwitch.performClick()
            }

            if (localDatabase.isFirstStart()) {
                localDatabase.setFirstStart()

                Firebase.analytics.logEvent("Vydali_vse_prava", null)
                Log.d("Analytics", "Log event: Vydali_vse_prava")

                binding.recommendAppsLockedLayout.isVisible = true
                binding.recommendOkBtn.setOnClickListener {
                    binding.recommendAppsLockedLayout.isVisible = false
                    Firebase.analytics.logEvent("ekran_glavnyy_pervyy_prosmotr", null)
                    Log.d("Analytics", "Log event: ekran_glavnyy_pervyy_prosmotr")
                }
            }
        }

        if (nowVisible && !binding.permissionsLayout.isVisible) {
            Firebase.analytics.logEvent("ekran_vydachi_razresheniy", null)
            Log.d("Analytics", "Log event: ekran_vydachi_razresheniy")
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