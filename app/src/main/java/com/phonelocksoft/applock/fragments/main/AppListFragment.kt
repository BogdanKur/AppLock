package com.phonelocksoft.applock.fragments.main

import android.Manifest
import android.animation.ValueAnimator
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Shader
import android.graphics.Shader.TileMode
import android.graphics.drawable.ColorDrawable
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.text.TextPaint
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import androidx.activity.result.contract.ActivityResultContracts
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.animation.addListener
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.GravityCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.isVisible
import androidx.core.view.updateLayoutParams
import androidx.core.view.updatePadding
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import androidx.viewpager2.widget.ViewPager2.OnPageChangeCallback
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.tabs.TabLayoutMediator
import com.google.firebase.analytics.ktx.analytics
import com.google.firebase.ktx.Firebase
import com.google.firebase.remoteconfig.ktx.remoteConfig
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.activities.overlay.PermissionHintActivity
import com.phonelocksoft.applock.activities.overlay.XiaomiOptimizationHintActivity
import com.phonelocksoft.applock.activities.overlay.XiaomiOverlayHintActivity
import com.phonelocksoft.applock.adapters.AppTypeAdapter
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentAppListBinding
import com.phonelocksoft.applock.databinding.LayoutUseProVersionBinding
import com.phonelocksoft.applock.databinding.LayoutUseStandartVersionBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.IntrudersFragment
import com.phonelocksoft.applock.fragments.dialog.IntrudersBottomSheetFragment
import com.phonelocksoft.applock.fragments.dialog.RatingFragment
import com.phonelocksoft.applock.fragments.paywall.PayWall1Fragment
import com.phonelocksoft.applock.fragments.paywall.PayWall2Fragment
import com.phonelocksoft.applock.fragments.paywall.PayWall3Fragment
import com.phonelocksoft.applock.services.FService
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.AutoStartHelper
import com.phonelocksoft.applock.utils.ServiceConfig
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.isPermissionOverlayEnabled
import com.phonelocksoft.applock.utils.isPermissionUsageStatsEnabled
import com.phonelocksoft.applock.utils.openUrl
import com.phonelocksoft.applock.utils.setupBottomNavigation
import com.phonelocksoft.applock.utils.showAds
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject


@AndroidEntryPoint
class AppListFragment : Fragment() {
    private val TAG = "AppListFragment"
    private lateinit var binding: FragmentAppListBinding
    private lateinit var permissionPrefs: SharedPreferences

    private var adapter: AppTypeAdapter? = null

    private val pushPermissionLauncher =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) {
            if (it) {
                pushPermissionBody()
            } else {
                binding.appSwitch.isChecked = false
            }
        }

    private var pushPermissionBody: () -> Unit = {}

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceManager: ServiceManager

    @Inject
    lateinit var serviceConfig: ServiceConfig

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var subManager: SubManager

    private val model: MainViewModel by activityViewModels()

    private var lockClickCount = 0

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentAppListBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            requireActivity().window.statusBarColor = Color.TRANSPARENT
            adsManager.addInitializeListener { binding.bottomNavigation.showAds(adsManager) }
            updateIntruders(false)

            binding.proCrystalIndicator.clearAnimation()
            val hasProAccess = subManager.hasProAccess()
            binding.proTextIndicator.isVisible = hasProAccess
            binding.proCrystalIndicator.isVisible = !hasProAccess
            if (!subManager.hasProAccess()) {
                startProCrystalIndicatorAnim()
            }

            syncNavigationDrawer()
        }
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        findFragmentNavigator().rootFragments =
            listOf(
                AppListFragment::class.java.name,
                SettingsFragment::class.java.name,
                AdvancedFragment::class.java.name
            )
        requireActivity().window.statusBarColor = Color.TRANSPARENT
        adsManager.addInitializeListener { binding.bottomNavigation.showAds(adsManager) }

        binding.proCrystalIndicator.clearAnimation()
        val hasProAccess = subManager.hasProAccess()
        binding.proTextIndicator.isVisible = hasProAccess
        binding.proCrystalIndicator.isVisible = !hasProAccess
        if (!subManager.hasProAccess()) {
            startProCrystalIndicatorAnim()
        }

        binding.proCrystalIndicator.setOnClickListener {
            subManager.showSubscriptionFragment(findFragmentNavigator(), false)
        }

        syncNavigationDrawer()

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
            adapter = AppTypeAdapter(apps, localDatabase, onLockClicked = {
                lockClickCount++
                if (lockClickCount % Firebase.remoteConfig.getLong("main_page_ads_trigger_count") == 0L) {
                    adsManager.showInterstitial(
                        "main_page_lock",
                        requireActivity()
                    )
                }
            })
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
            pushPermissionBody = {
                localDatabase.setAppActivated(true)
                updateAppStatus()
                (requireActivity() as MainActivity).showNotification(
                    getString(R.string.app_lock_activated),
                    true
                )
            }
            processPushPermission()
        }
        binding.appSwitch.setOnClickListener {
            pushPermissionBody = {
                localDatabase.setAppActivated(!localDatabase.isAppActivated())
                updateAppStatus()
            }
            if (!localDatabase.isAppActivated()) {
                processPushPermission()
            } else {
                pushPermissionBody()
            }
        }
        updateAppStatus()

        binding.icMenu.setOnClickListener {
            binding.content.openDrawer(GravityCompat.START)
        }

        setupNavDrawer()
        updateIntruders(true)
        binding.icMask.setOnClickListener {
            openIntruderScreen()
        }
        binding.icMask2.setOnClickListener {
            openIntruderScreen()
        }

        binding.navigationView.standartQuestionIcon.setOnClickListener {
            showStandartVersionDialog()
        }
        binding.navigationView.proQuestionIcon.setOnClickListener {
            showProVersionDialog()
        }
        binding.navigationView.proLayoutBtn.setOnClickListener {
            subManager.showSubscriptionFragment(findFragmentNavigator(), false)
        }

        binding.navigationView.payWall1Btn.setOnClickListener {
            findFragmentNavigator().navigate(PayWall1Fragment(), false)
        }
        binding.navigationView.payWall2Btn.setOnClickListener {
            findFragmentNavigator().navigate(PayWall2Fragment(), false)
        }
        binding.navigationView.payWall3Btn.setOnClickListener {
            findFragmentNavigator().navigate(PayWall3Fragment(), false)
        }

        binding.navigationView.subManagementText.setOnClickListener {
            subManager.openSubscriptionManagementScreen(requireActivity())
        }
    }

    private fun startProCrystalIndicatorAnim() {
        binding.proCrystalIndicator.startAnimation(
            AnimationUtils.loadAnimation(
                requireContext(),
                R.anim.crystall_anim
            ).apply {
                repeatCount = -1
                repeatMode = Animation.REVERSE
            }
        )
    }

    private fun showProVersionDialog() {
        val view = LayoutUseProVersionBinding.inflate(layoutInflater)
        val alert = MaterialAlertDialogBuilder(requireContext())
            .setView(view.root)
            .setCancelable(true)
            .show()

        alert.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        view.closeBtn.setOnClickListener {
            alert.cancel()
        }

        val paint: TextPaint = view.title.paint
        val width = paint.measureText(view.title.text.toString())

        val textShader: Shader = LinearGradient(
            0f,
            0f,
            width,
            0f,
            intArrayOf(Color.parseColor("#EF6161"), Color.parseColor("#FFC774")),
            floatArrayOf(0f, 1f),
            TileMode.CLAMP
        )
        view.title.paint.shader = textShader
    }

    private fun showStandartVersionDialog() {
        val view = LayoutUseStandartVersionBinding.inflate(layoutInflater)
        val alert = MaterialAlertDialogBuilder(requireContext())
            .setView(view.root)
            .setCancelable(true)
            .show()
        alert.window?.setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
        view.goToProBtn.setOnClickListener {
            subManager.showSubscriptionFragment(findFragmentNavigator(), false)
            alert.cancel()
        }
        view.closeBtn.setOnClickListener {
            alert.cancel()
        }
    }

    private fun syncNavigationDrawer() {
        binding.navigationView.header.setImageResource(
            if (subManager.hasProAccess()) R.drawable.drawer_top_pro_bg else R.drawable.drawer_top_regular_bg
        )
        binding.navigationView.proVersionIcon.isVisible = subManager.hasProAccess()
        binding.navigationView.proVersionText.isVisible = subManager.hasProAccess()
        binding.navigationView.proQuestionIcon.isVisible = subManager.hasProAccess()
        binding.navigationView.subManagementText.isVisible =
            subManager.hasProAccess() && subManager.hasSubscription()
        binding.navigationView.subManagementArrow.isVisible =
            subManager.hasProAccess() && subManager.hasSubscription()

        if (subManager.hasProAccess()) {
            if (subManager.hasSubscription()) {
                binding.navigationView.proVersionIcon.updateLayoutParams<ConstraintLayout.LayoutParams> {
                    bottomMargin = 0
                }
            } else {
                binding.navigationView.proVersionIcon.updateLayoutParams<ConstraintLayout.LayoutParams> {
                    bottomMargin = (5 * resources.displayMetrics.density).toInt()
                }
            }
        }

        binding.navigationView.proLayout.isVisible = !subManager.hasProAccess()
        binding.navigationView.freeIcon.isVisible = !subManager.hasProAccess()
        binding.navigationView.standartVersionText.isVisible = !subManager.hasProAccess()
        binding.navigationView.standartQuestionIcon.isVisible = !subManager.hasProAccess()
    }

    private fun openIntruderScreen() {
        if (localDatabase.getIntruderSelfieEnabled() && ContextCompat.checkSelfPermission(
                requireContext(), Manifest.permission.CAMERA
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            findFragmentNavigator().navigate(IntrudersFragment(), slideAnim = true)
        } else {
            findFragmentNavigator().navigate(AdvancedFragment(), arguments = Bundle().apply {
                putBoolean(AdvancedFragment.SCROLL_TO_INTRUDER, true)
            })
        }
    }

    private fun processPushPermission() {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU || true) {
            pushPermissionBody()
        } else {
            if (ContextCompat.checkSelfPermission(
                    requireContext(),
                    Manifest.permission.POST_NOTIFICATIONS
                ) == PackageManager.PERMISSION_GRANTED
            ) {
                pushPermissionBody()
            } else {
                serviceConfig.allowedAll = true
                serviceConfig.permissionScreenMain = true
                pushPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    private fun setupNavDrawer() {
        with(binding.navigationView) {
            val packageName = requireContext().packageName
            icArrowBack.setOnClickListener {
                binding.content.closeDrawer(GravityCompat.START)
            }
            rateLayout.setOnClickListener {
                if (!requireActivity().isFinishing) {
                    RatingFragment().show(
                        requireActivity().supportFragmentManager,
                        RatingFragment::class.java.name
                    )
                }
            }
            shareLayout.setOnClickListener {
                serviceConfig.allowedAll = true
                serviceConfig.permissionScreenMain = true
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
        binding.appSwitch.isChecked = localDatabase.isAppActivated()
        TransitionManager.beginDelayedTransition(binding.root, AutoTransition().apply {
            duration = 200
        })
        binding.appInactiveCard.isVisible = !localDatabase.isAppActivated()
//        binding.mainContent.isVisible = localDatabase.isAppActivated()
    }

    private fun updateList() {
        viewLifecycleOwner.lifecycleScope.launch {
            adapter?.textFilter = binding.searchEdittext.text.toString()
            adapter?.notifyDataSetChanged()
        }
    }

    override fun onResume() {
        super.onResume()
        checkPermissions()
    }

    private fun checkPermissions() {
        permissionPrefs =
            requireContext().getSharedPreferences("permissionPrefs", Context.MODE_PRIVATE)

        var isMiui = false
        CoroutineScope(Dispatchers.Default).launch {
            isMiui = FService.isMiui(requireContext().packageManager)
        }

        if (binding.permissionsLayout.isVisible && isPermissionOverlayEnabled(requireContext()) && !binding.alertWindowSwitch.isChecked) {
            Firebase.analytics.logEvent("ekran_posle_vydachi_prav_1", null)
            Log.d("Analytics", "Log event: ekran_posle_vydachi_prav_1")
        }

        binding.alertWindowSwitch.isChecked = isPermissionOverlayEnabled(requireContext())
        if (!isPermissionOverlayEnabled(requireContext())) {
            binding.alertWindowPermissionLayout.setOnClickListener {
                (requireActivity() as MainActivity).waitForPermission {
                    return@waitForPermission isPermissionOverlayEnabled(it)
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

        if (binding.permissionsLayout.isVisible && isPermissionUsageStatsEnabled(requireContext()) && !binding.usageStatsSwitch.isChecked) {
            Firebase.analytics.logEvent("ekran_posle_vydachi_prav_2", null)
            Log.d("Analytics", "Log event: ekran_posle_vydachi_prav_2")
        }

        binding.usageStatsSwitch.isChecked = isPermissionUsageStatsEnabled(requireContext())
        if (!isPermissionUsageStatsEnabled(requireContext())) {
            binding.usageStatsPermissionLayout.setOnClickListener {
                (requireActivity() as MainActivity).showToastHint(getString(R.string.give_data_access_permission))
                (requireActivity() as MainActivity).waitForPermission {
                    return@waitForPermission isPermissionUsageStatsEnabled(it)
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
                    if (isMiui && FService.isMiuiHiddenActivityExists(requireContext().packageManager)) {
                        XiaomiOptimizationHintActivity.showView(requireActivity() as MainActivity)
                    }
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

        val nowVisible = !isPermissionUsageStatsEnabled(requireContext())
                || !isPermissionOverlayEnabled(requireContext())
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

                TransitionManager.beginDelayedTransition(binding.root, AutoTransition())

                binding.recommendAppsLockedLayout.isVisible = true
                binding.recommendOkBtn.setOnClickListener {
                    binding.recommendAppsLockedLayout.isVisible = false
                    Firebase.analytics.logEvent("ekran_glavnyy_pervyy_prosmotr", null)
                    Log.d("Analytics", "Log event: ekran_glavnyy_pervyy_prosmotr")

                    adsManager.showInterstitial(
                        "recommended_apps_block",
                        requireActivity()
                    )
                }
            }
        }

        if (nowVisible && !binding.permissionsLayout.isVisible) {
            Firebase.analytics.logEvent("ekran_vydachi_razresheniy", null)
            Log.d("Analytics", "Log event: ekran_vydachi_razresheniy")
        }
        binding.permissionsLayout.isVisible = nowVisible

        if (!nowVisible) {
            (requireActivity() as MainActivity).updateConfigAndStartRatingTask()
            //NewAppInstalledActivity.checkNewApps(requireContext(), true, serviceConfig)
        }
    }

    private fun isPermissionUsageStatsEnabled(context: Context): Boolean {
        return context.isPermissionUsageStatsEnabled()
    }

    private fun isPermissionOverlayEnabled(context: Context): Boolean =
        context.isPermissionOverlayEnabled()

    private fun isPermission4Enabled(): Boolean {
        return permissionPrefs.getBoolean("optimizationSet", false)
    }

    private fun isPermission5Enabled() = permissionPrefs.getBoolean("autoStartSet", false)

    private fun updateIntruders(firstStart: Boolean) {
        val intruders = localDatabase.getIntruders()

        toDotAnimator?.removeAllListeners()
        toDotAnimator?.cancel()

        notToDotAnimator?.removeAllListeners()
        notToDotAnimator?.cancel()

        binding.icMask.alpha = 1f
        binding.icMask2.alpha = 1f

        if (intruders.isEmpty() || !localDatabase.getIntruderGalleryEnabled()) {
            binding.icMask.isVisible = true
            binding.icMask2.isVisible = false
            binding.icMask.setImageResource(R.drawable.ic_mask)
        } else {
            binding.icMask.isVisible = true
            binding.icMask2.isVisible = true
            binding.icMask.setImageResource(R.drawable.ic_mask_with_dot)
            binding.icMask2.setImageResource(R.drawable.ic_mask_with_no_dot)
            startMastToDotAnim()
        }

        if (firstStart && intruders.isNotEmpty() && localDatabase.getIntruderDialogEnabled()) {
            IntrudersBottomSheetFragment().show(
                requireActivity().supportFragmentManager,
                IntrudersBottomSheetFragment::class.java.name
            )
        }
    }

    private val maskAnimationDuration = 500L
    private var toDotAnimator: ValueAnimator? = null
    private fun startMastToDotAnim() {
        binding.icMask.alpha = 0f

        toDotAnimator = ValueAnimator.ofFloat(0f, 1f)
            .setDuration(maskAnimationDuration)

        toDotAnimator?.addUpdateListener {
            binding.icMask.alpha = it.animatedValue as Float
        }
        toDotAnimator?.addListener(onEnd = {
            startMastWithNoDotAnim()
        })
        toDotAnimator?.start()
    }

    private var notToDotAnimator: ValueAnimator? = null
    private fun startMastWithNoDotAnim() {
        binding.icMask.alpha = 1f

        notToDotAnimator = ValueAnimator.ofFloat(1f, 0f)
            .setDuration(maskAnimationDuration)

        notToDotAnimator?.addUpdateListener {
            binding.icMask.alpha = it.animatedValue as Float
        }
        notToDotAnimator?.addListener(onEnd = {
            startMastToDotAnim()
        })
        notToDotAnimator?.start()
    }
}