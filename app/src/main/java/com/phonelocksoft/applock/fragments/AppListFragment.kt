package com.phonelocksoft.applock.fragments

import android.app.AppOpsManager
import android.app.admin.DevicePolicyManager
import android.content.*
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Adapter
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import androidx.core.view.GravityCompat
import androidx.core.view.isVisible
import androidx.core.widget.addTextChangedListener
import androidx.fragment.app.Fragment
import androidx.fragment.app.activityViewModels
import androidx.lifecycle.lifecycleScope
import com.phonelocksoft.applock.MainViewModel
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.adapters.AppListAdapter
import com.phonelocksoft.applock.databinding.FragmentAppListBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.AppsType
import com.phonelocksoft.applock.receivers.MyDeviceAdminReceiver
import com.phonelocksoft.applock.services.ServiceManager
import com.phonelocksoft.applock.utils.AutoStartHelper
import com.phonelocksoft.applock.utils.openUrl
import com.phonelocksoft.applock.utils.setupBottomNavigation
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import javax.inject.Inject


@AndroidEntryPoint
class AppListFragment : Fragment() {
    private lateinit var binding: FragmentAppListBinding
    private lateinit var permissionPrefs: SharedPreferences

    private var needToast: Boolean = false
    private var lastToast: Toast? = null
    private var appsType = AppsType.ALL
    private var adapter: AppListAdapter? = null

    @Inject
    lateinit var localDatabase: LocalDatabase

    @Inject
    lateinit var serviceManager: ServiceManager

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
        requireActivity().window.statusBarColor = ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        setupTabs()
        setupBottomNavigation(binding.bottomNavigation)

        binding.searchEdittext.addTextChangedListener {
            updateList()
        }

        model.packagesList.observe(viewLifecycleOwner) { apps ->
            viewLifecycleOwner.lifecycleScope.launch {
                val selectedApps = localDatabase.getLockedApps()
                adapter = AppListAdapter(apps, selectedApps)
                adapter!!.appsType = appsType
                adapter!!.loadPackages()

                adapter!!.setOnPackageChanged {
                    localDatabase.setLockedApps(it)
                }
                binding.appsRecycler.adapter = adapter!!
                binding.noAppsLayout.isVisible = adapter!!.filteredPackages.isEmpty()
            }
        }

        binding.activateText.setOnClickListener {
            localDatabase.setAppActivated(true)
            updateAppStatus()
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
                val pInfo: PackageInfo = requireContext().packageManager.getPackageInfo(packageName, 0)
                pInfo.versionName
            } catch (e: PackageManager.NameNotFoundException) {
                e.printStackTrace()
                ""
            }
            versionText.text = "Version ${versionName}"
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
    }

    override fun onResume() {
        super.onResume()
        needToast = false
        lastToast?.cancel()
        checkPermissions()
    }

    override fun onPause() {
        super.onPause()
        lifecycleScope.launch {
            while (needToast) {
                lastToast = Toast.makeText(
                    requireContext(),
                    getString(R.string.scroll_and_enable),
                    Toast.LENGTH_LONG
                )
                lastToast?.show()
                delay(3500L)
            }
        }
    }

    private fun checkPermissions() {
        permissionPrefs =
            requireContext().getSharedPreferences("permissionPrefs", Context.MODE_PRIVATE)
        val activeSwitch = R.drawable.ic_switch_active
        val inactiveSwitch = R.drawable.ic_switch_inactive

        binding.adminSwitch.setImageResource(if (isPermission2Enabled()) activeSwitch else inactiveSwitch)
        if (!isPermission2Enabled()) {
            binding.adminPermissionLayout.setOnClickListener {
                startHint {
                    val mDeviceAdminSample =
                        ComponentName(requireContext(), MyDeviceAdminReceiver::class.java)
                    val intent = Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN).apply {
                        putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, mDeviceAdminSample)
                        putExtra(
                            DevicePolicyManager.EXTRA_ADD_EXPLANATION,
                            getString(R.string.app_name)
                        )
                    }
                    startActivityForResult(intent, 0)
                }
            }
        } else {
            binding.adminPermissionLayout.setOnClickListener(null)
        }

        binding.autostartSwitch.setImageResource(if (isPermission5Enabled()) activeSwitch else inactiveSwitch)
        if (!isPermission5Enabled()) {
            binding.autostartPermissionLayout.setOnClickListener {
                startHint {
                    permissionPrefs.edit { putBoolean("autoStartSet", true) }
                    AutoStartHelper.getInstance().getAutoStartPermission(requireContext())
                    checkPermissions()
                }
            }
        } else {
            binding.autostartPermissionLayout.setOnClickListener(null)
        }

        binding.alertWindowSwitch.setImageResource(if (isPermission3Enabled()) activeSwitch else inactiveSwitch)
        if (!isPermission3Enabled()) {
            binding.alertWindowPermissionLayout.setOnClickListener {
                startHint {
                    val intent =
                        Intent(
                            Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                            Uri.parse("package:${requireContext().packageName}")
                        )
                    startActivityForResult(intent, 0)
                }
            }
        } else {
            binding.alertWindowPermissionLayout.setOnClickListener(null)
        }

        binding.usageStatsSwitch.setImageResource(if (isPermission1Enabled()) activeSwitch else inactiveSwitch)
        if (!isPermission1Enabled()) {
            binding.usageStatsPermissionLayout.setOnClickListener {
                startHint {
                    val intent = Intent(
                        Settings.ACTION_USAGE_ACCESS_SETTINGS,
                        Uri.parse("package:${requireContext().packageName}")
                    )
                    startActivity(intent)
                }
            }
        } else {
            binding.usageStatsPermissionLayout.setOnClickListener(null)
        }

        binding.optimizationSwitch.setImageResource(if (isPermission4Enabled()) activeSwitch else inactiveSwitch)
        if (!isPermission4Enabled()) {
            binding.optimizationPermissionLayout.setOnClickListener {
                startHint {
                    permissionPrefs.edit { putBoolean("optimizationSet", true) }
                    val intent = Intent(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS)
                    intent.data = Uri.parse("package:${requireContext().packageName}")
                    intent.flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
                    startActivity(intent)
                    checkPermissions()
                }
            }
        } else {
            binding.optimizationPermissionLayout.setOnClickListener(null)
        }

        binding.permissionsLayout.isVisible =
            !isPermission1Enabled()
                    || !isPermission2Enabled()
                    || !isPermission3Enabled()
                    || !isPermission4Enabled()
                    || !isPermission5Enabled()
    }

    private fun startHint(body: () -> Unit) {
        binding.permissionsHintLayout.isVisible = true
        val uri: Uri =
            Uri.parse("android.resource://" + requireContext().packageName.toString() + "/" + R.raw.select_animation)
        binding.hintView.setVideoURI(uri)
        binding.hintView.setBackgroundColor(Color.TRANSPARENT)
        binding.hintView.setZOrderOnTop(true)
        binding.hintView.setOnPreparedListener { mp -> mp.isLooping = true }
        binding.hintView.start()
        binding.hintOkBtn.setOnClickListener {
            binding.permissionsHintLayout.isVisible = false
            needToast = true
            body()
        }
    }

    private fun isPermission1Enabled(): Boolean {
        return try {
            val packageManager = requireContext().packageManager
            val applicationInfo = packageManager.getApplicationInfo(requireContext().packageName, 0)
            val appOpsManager =
                requireContext().getSystemService(Context.APP_OPS_SERVICE) as AppOpsManager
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

    private fun isPermission2Enabled(): Boolean {
        val dpm =
            requireContext().getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
        val list = dpm.activeAdmins ?: return false
        return list.any { it.packageName == requireContext().packageName }
    }

    private fun isPermission3Enabled(): Boolean = Settings.canDrawOverlays(requireContext())

    private fun isPermission4Enabled(): Boolean {
        return permissionPrefs.getBoolean("optimizationSet", false)
    }

    private fun isPermission5Enabled() = permissionPrefs.getBoolean("autoStartSet", false)
}