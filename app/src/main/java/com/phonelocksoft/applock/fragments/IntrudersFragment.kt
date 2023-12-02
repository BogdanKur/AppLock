package com.phonelocksoft.applock.fragments

import android.content.Context
import android.graphics.Color
import android.net.ConnectivityManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.transition.AutoTransition
import androidx.transition.TransitionManager
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.adapters.IntruderAdapter
import com.phonelocksoft.applock.ads.AdsManager
import com.phonelocksoft.applock.databinding.FragmentIntrudersBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.Intruder
import com.phonelocksoft.applock.subscription.SubManager
import com.phonelocksoft.applock.utils.ChangeBoundsTransition
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBackText
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject


@AndroidEntryPoint
class IntrudersFragment : Fragment() {
    private lateinit var binding: FragmentIntrudersBinding

    @Inject
    lateinit var localDatabase: LocalDatabase
    private lateinit var intruderAdapter: IntruderAdapter

    @Inject
    lateinit var adsManager: AdsManager

    @Inject
    lateinit var subManager: SubManager

    private var isExpandMode = false
    private var currentList = listOf<Intruder>()

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentIntrudersBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onHiddenChanged(hidden: Boolean) {
        super.onHiddenChanged(hidden)
        if (!hidden) {
            initUi()
        }
    }

    private fun initUi() {
        updateAdapter()

        binding.actionText.text =
            if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)

        minimize()
        binding.noIntrudersLayout.isVisible = currentList.isEmpty()
        binding.listLayout.isVisible = currentList.isNotEmpty()
        binding.actionText.isVisible = currentList.isNotEmpty()
        localDatabase.setIntruderGalleryEnabled(false)
        binding.unlockInProBtn.isVisible = !subManager.hasProAccess()
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        binding.backText.doOnPreDraw {
            setupBackText(binding.backText, binding.headerTitle)
        }
        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }
        binding.backBtn.setOnClickListener {
            findFragmentNavigator().popBackStack()
        }
        binding.unlockInProBtn.setOnClickListener {
            subManager.showSubscriptionFragment(findFragmentNavigator(), false)
        }

        binding.removeBtn.setOnClickListener {
            if (currentList.any { it.selected }) {
                val removeUuids = currentList.filter { it.selected }.map { it.uuid }

                val removeIndexes =
                    currentList.withIndex().filter { it.value.selected }.map { it.index }

                val anim: Animation = AnimationUtils.loadAnimation(
                    requireContext(),
                    android.R.anim.slide_out_right
                )
                anim.duration = ChangeBoundsTransition.duration

                for (i in removeIndexes) {
                    val v =
                        binding.intrudersRecycler.findViewHolderForAdapterPosition(i) ?: continue
                    v.itemView.startAnimation(anim)
                }

                localDatabase.setIntruders(
                    localDatabase.getIntruders().filter { it.uuid !in removeUuids })

                if (!binding.noIntrudersLayout.isVisible && localDatabase.getIntruders()
                        .isEmpty()
                ) {
                    Handler(Looper.getMainLooper()).postDelayed({
                        binding.intrudersRecycler.isVisible = false
                        TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
                        binding.noIntrudersLayout.isVisible = true
                        binding.listLayout.isVisible = false
                        binding.actionText.isVisible = false
                    }, ChangeBoundsTransition.duration)
                } else {
                    minimize()
                }
            }
        }

        binding.actionText.setOnClickListener {
            if (isExpandMode) {
                minimize()
            } else {
                expand()
            }
            binding.actionText.text =
                if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)
        }

        initUi()
    }

    private fun updateSelectBtn() {
        binding.selectAllCircle.setImageResource(if (currentList.all { it.selected }) R.drawable.ic_language_selected else R.drawable.ic_circle_border)

        val selectedAny = currentList.any { it.selected }
        val colorRemove = Color.parseColor("#EF6161")
        val colorNoRemove = Color.parseColor("#FFBCBC")
        binding.removeText.setTextColor(if (selectedAny) colorRemove else colorNoRemove)
        binding.removeIcon.setColorFilter(if (selectedAny) colorRemove else colorNoRemove)
    }

    private fun openIntruder(intruder: Intruder, unlocked: Boolean) {
        findFragmentNavigator().navigate(
            IntruderDetailsFragment().apply {
                arguments = Bundle().apply {
                    putString(IntruderDetailsFragment.INTRUDER_UUID, intruder.uuid)
                    putBoolean(IntruderDetailsFragment.INTRUDER_UNLOCKED, unlocked)
                }
            }, slideAnim = true
        )
    }

    private fun expand() {
        isExpandMode = true
        binding.actionText.text =
            if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)

        TransitionManager.beginDelayedTransition(binding.root, ChangeBoundsTransition())

        syncUnlockedStateForSub()
        currentList = localDatabase.getIntruders().sortedBy { it.timestamp }.map {
            it.expanded = true
            it
        }
        binding.selectAllBtn.isVisible = true
        binding.removeBtn.isVisible = true

        intruderAdapter.submitList(currentList)

        binding.selectAllCircle.setOnClickListener {
            val needSelect = !currentList.all { it.selected }
            currentList = currentList.map {
                it.copy().apply {
                    expanded = true
                    selected = needSelect
                }
            }
            intruderAdapter.submitList(currentList)
            updateSelectBtn()
        }
        updateSelectBtn()
        binding.unlockInProBtn.isVisible = false
    }

    private fun minimize() {
        isExpandMode = false
        binding.actionText.text =
            if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)

        TransitionManager.beginDelayedTransition(binding.root, ChangeBoundsTransition())

        syncUnlockedStateForSub()
        currentList = localDatabase.getIntruders().sortedBy { it.timestamp }.map {
            it.expanded = false
            it
        }
        binding.selectAllBtn.isVisible = false
        binding.removeBtn.isVisible = false
        intruderAdapter.submitList(currentList)
        binding.unlockInProBtn.isVisible = !subManager.hasProAccess()
    }

    private fun syncUnlockedStateForSub() {
        if (subManager.hasProAccess()) {
            localDatabase.setIntruders(localDatabase.getIntruders().map {
                it.copy(
                    unlocked = true
                )
            })
        }
    }

    private fun updateAdapter() {
        intruderAdapter = IntruderAdapter(subManager.hasProAccess() ,{
            if (!it.unlocked && !subManager.hasProAccess()) {
                if (isNetworkConnected()) {
                    if (adsManager.hasRewarded("ads_for_show_intruder")) {
                        adsManager.showRewarded("ads_for_show_intruder", requireActivity(), true) {
                            openIntruder(it, true)
                        }
                    } else {
                        openIntruder(it, true)
                    }
                } else {
                    showNoInternetConnection()
                }
            } else {
                openIntruder(it, true)
            }
        }, {
            if (!isExpandMode) {
                expand()
            }
        }, {
            updateSelectBtn()
        }, {
            openIntruder(it, false)
        })
        binding.intrudersRecycler.adapter = intruderAdapter
        binding.intrudersRecycler.itemAnimator = null
    }

    private fun isNetworkConnected(): Boolean {
        val cm =
            requireContext().getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager?
        return cm!!.activeNetworkInfo != null && cm.activeNetworkInfo!!.isConnected
    }

    private fun showNoInternetConnection() {
        TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
        binding.noInternetLayout.isVisible = true
        binding.yesTextAlert.setOnClickListener {
            TransitionManager.beginDelayedTransition(binding.root, AutoTransition())
            binding.noInternetLayout.isVisible = false
        }
    }
}