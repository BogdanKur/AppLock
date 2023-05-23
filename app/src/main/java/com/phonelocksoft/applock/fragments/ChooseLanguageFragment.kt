package com.phonelocksoft.applock.fragments

import android.app.Activity
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import androidx.navigation.fragment.findNavController
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.databinding.FragmentChooseLanguageBinding
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import dagger.hilt.android.AndroidEntryPoint
import java.util.*


@AndroidEntryPoint
class ChooseLanguageFragment : Fragment() {
    private lateinit var binding: FragmentChooseLanguageBinding

    private val languages = listOf(
        Pair("en", "English"),
        Pair("ru", "Русский"),
        Pair("de", "Deutsch"),
        Pair("fr", "Français"),
        Pair("es", "Español"),
        Pair("ja", "日本")
    )
    private val languageCodes = languages.map { it.first }
    private var language = ""

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = FragmentChooseLanguageBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        requireActivity().window.statusBarColor =
            ContextCompat.getColor(requireContext(), R.color.app_screen_bg)

        binding.root.doOnApplyWindowInsets { view, insets, rect ->
            view.updatePadding(
                top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
                bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            )
            insets
        }

        binding.backBtn.setOnClickListener {
            findNavController().popBackStack()
        }

        binding.saveBtn.setOnClickListener {
            setLocale(requireActivity(), language)
            (requireActivity() as MainActivity).showNotification(getString(R.string.language_changed))
            findNavController().popBackStack()
        }

        val currentLanguage = Locale.getDefault().language
        language = if (currentLanguage in languageCodes) currentLanguage else "en"

        binding.ruLayout.setOnClickListener {
            language = "ru"
            updateLanguage()
        }
        binding.enLayout.setOnClickListener {
            language = "en"
            updateLanguage()
        }
        binding.deLayout.setOnClickListener {
            language = "de"
            updateLanguage()
        }
        binding.frLayout.setOnClickListener {
            language = "fr"
            updateLanguage()
        }
        binding.esLayout.setOnClickListener {
            language = "es"
            updateLanguage()
        }
        binding.jaLayout.setOnClickListener {
            language = "ja"
            updateLanguage()
        }
        updateLanguage()
    }

    private fun setLocale(activity: Activity, languageCode: String) {
        val locale = Locale(languageCode)
        Locale.setDefault(locale)
        val resources = activity.resources
        val config: Configuration = resources.configuration
        config.setLocale(locale)
        resources.updateConfiguration(config, resources.displayMetrics)
    }

    private fun updateLanguage() {
        binding.enBox.setImageResource(if (language == "en") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.ruBox.setImageResource(if (language == "ru") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.deBox.setImageResource(if (language == "de") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.frBox.setImageResource(if (language == "fr") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.esBox.setImageResource(if (language == "es") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.jaBox.setImageResource(if (language == "ja") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
    }
}