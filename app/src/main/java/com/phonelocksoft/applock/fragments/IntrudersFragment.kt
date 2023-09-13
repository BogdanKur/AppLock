package com.phonelocksoft.applock.fragments

import android.graphics.Color
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.isVisible
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.adapters.IntruderAdapter
import com.phonelocksoft.applock.databinding.FragmentIntrudersBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.model.Intruder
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
            val intrudersUuids = localDatabase.getIntruders().map { it.uuid }
            currentList = currentList.filter { it.uuid in intrudersUuids }
            intruderAdapter.submitList(currentList)
        }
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

        intruderAdapter = IntruderAdapter({
            openIntruder(it)
        }, {
            if (!isExpandMode) {
                expand()
            }
        }, {
            updateSelectBtn()
        })
        binding.intrudersRecycler.adapter = intruderAdapter
        binding.intrudersRecycler.itemAnimator = null

        binding.actionText.text =
            if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)
        binding.actionText.setOnClickListener {
            if (isExpandMode) {
                minimize()
            } else {
                expand()
            }
            binding.actionText.text =
                if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)
        }

        binding.removeBtn.setOnClickListener {
            if (currentList.any { it.selected }) {
                val removeUuids = currentList.filter { it.selected }.map { it.uuid }
                localDatabase.setIntruders(
                    localDatabase.getIntruders().filter { it.uuid !in removeUuids })
                minimize()
            }
        }

        minimize()

        binding.noIntrudersLayout.isVisible = currentList.isEmpty()
        binding.listLayout.isVisible = currentList.isNotEmpty()
    }

    private fun updateSelectBtn() {
        binding.selectAllCircle.setImageResource(if (currentList.all { it.selected }) R.drawable.ic_language_selected else R.drawable.ic_circle_border)

        val selectedAny = currentList.any { it.selected }
        val colorRemove = Color.parseColor("#EF6161")
        val colorNoRemove = Color.parseColor("#FFBCBC")
        binding.removeText.setTextColor(if (selectedAny) colorRemove else colorNoRemove)
        binding.removeIcon.setColorFilter(if (selectedAny) colorRemove else colorNoRemove)
    }

    private fun openIntruder(intruder: Intruder) {
        findFragmentNavigator().navigate(
            IntruderDetailsFragment().apply {
                arguments = Bundle().apply {
                    putString(IntruderDetailsFragment.INTRUDER_UUID, intruder.uuid)
                }
            }, slideAnim = true
        )
    }

    private fun expand() {
        isExpandMode = true
        binding.actionText.text =
            if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)

        //TransitionManager.beginDelayedTransition(binding.root, AutoTransition())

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
    }

    private fun minimize() {
        isExpandMode = false
        binding.actionText.text =
            if (isExpandMode) getString(R.string.cancel) else getString(R.string.choice)

        //TransitionManager.beginDelayedTransition(binding.root, AutoTransition())

        currentList = localDatabase.getIntruders().sortedBy { it.timestamp }.map {
            it.expanded = false
            it
        }
        binding.selectAllBtn.isVisible = false
        binding.removeBtn.isVisible = false
        intruderAdapter.submitList(currentList)
    }
}