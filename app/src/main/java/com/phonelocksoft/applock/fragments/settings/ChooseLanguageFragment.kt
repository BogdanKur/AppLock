package com.phonelocksoft.applock.fragments.settings

import android.app.Activity
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.doOnPreDraw
import androidx.core.view.updatePadding
import androidx.fragment.app.Fragment
import com.phonelocksoft.applock.R
import com.phonelocksoft.applock.activities.MainActivity
import com.phonelocksoft.applock.databinding.FragmentChooseLanguageBinding
import com.phonelocksoft.applock.db.LocalDatabase
import com.phonelocksoft.applock.fragments.main.SettingsFragment
import com.phonelocksoft.applock.utils.doOnApplyWindowInsets
import com.phonelocksoft.applock.utils.findFragmentNavigator
import com.phonelocksoft.applock.utils.setupBackText
import dagger.hilt.android.AndroidEntryPoint
import java.util.*
import javax.inject.Inject


@AndroidEntryPoint
class ChooseLanguageFragment : Fragment() {
    private lateinit var binding: FragmentChooseLanguageBinding

    private val languages = listOf(
        Pair("en", "English"),
        Pair("ru", "Русский"),
        Pair("de", "Deutsch"),
        Pair("fr", "Français"),
        Pair("es", "Español"),
        Pair("ja", "日本"),
        Pair("ca", "Català"),
        Pair("hr", "Hrvatski"),
        Pair("nl", "Nederlands"),
        Pair("fi", "Suomalainen"),
        Pair("hi", "हिंदी"),
        Pair("in", "Bahasa Indonesia"),
        Pair("it", "Italiano"),
        Pair("ko", "한국인"),
        Pair("ms", "Melayu"),
        Pair("pl", "Polski"),
        Pair("pt", "Português"),
        Pair("pt-rBR", "Português (Brasil)"),
        Pair("tr", "Türkçe"),
        Pair("vi", "Tiếng Việt"),
        Pair("th", "แบบไทย")
    )
    private val languageCodes = languages.map { it.first }
    private var language = ""

    @Inject
    lateinit var localDatabase: LocalDatabase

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

        binding.saveBtn.setOnClickListener {
            setLocale(requireActivity(), language)
            localDatabase.setLanguage(language)
            (requireActivity() as MainActivity).showNotification(getString(R.string.language_changed), true)
            findFragmentNavigator().navigate(SettingsFragment(), true)
            requireContext().sendBroadcast(Intent(ACTION_LANGUAGE_CHANGED))
        }

        val currentLanguage = localDatabase.getLanguage()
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
        binding.caLayout.setOnClickListener {
            language = "ca"
            updateLanguage()
        }
        binding.hrLayout.setOnClickListener {
            language = "hr"
            updateLanguage()
        }
        binding.nlLayout.setOnClickListener {
            language = "nl"
            updateLanguage()
        }
        binding.fiLayout.setOnClickListener {
            language = "fi"
            updateLanguage()
        }
        binding.hiLayout.setOnClickListener {
            language = "hi"
            updateLanguage()
        }
        binding.inLayout.setOnClickListener {
            language = "in"
            updateLanguage()
        }
        binding.itLayout.setOnClickListener {
            language = "it"
            updateLanguage()
        }
        binding.koLayout.setOnClickListener {
            language = "ko"
            updateLanguage()
        }
        binding.msLayout.setOnClickListener {
            language = "ms"
            updateLanguage()
        }
        binding.plLayout.setOnClickListener {
            language = "pl"
            updateLanguage()
        }
        binding.ptLayout.setOnClickListener {
            language = "pt"
            updateLanguage()
        }
        binding.ptBrLayout.setOnClickListener {
            language = "pt-rBR"
            updateLanguage()
        }
        binding.trLayout.setOnClickListener {
            language = "tr"
            updateLanguage()
        }
        binding.viLayout.setOnClickListener {
            language = "vi"
            updateLanguage()
        }
        binding.thLayout.setOnClickListener {
            language = "th"
            updateLanguage()
        }
        updateLanguage()
    }

    private fun updateLanguage() {
        binding.enBox.setImageResource(if (language == "en") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.ruBox.setImageResource(if (language == "ru") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.deBox.setImageResource(if (language == "de") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.frBox.setImageResource(if (language == "fr") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.esBox.setImageResource(if (language == "es") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.jaBox.setImageResource(if (language == "ja") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.caBox.setImageResource(if (language == "ca") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.hrBox.setImageResource(if (language == "hr") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.nlBox.setImageResource(if (language == "nl") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.fiBox.setImageResource(if (language == "fi") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.hiBox.setImageResource(if (language == "hi") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.inBox.setImageResource(if (language == "in") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.itBox.setImageResource(if (language == "it") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.koBox.setImageResource(if (language == "ko") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.msBox.setImageResource(if (language == "ms") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.plBox.setImageResource(if (language == "pl") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.ptBox.setImageResource(if (language == "pt") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.ptBrBox.setImageResource(if (language == "pt-rBR") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.trBox.setImageResource(if (language == "tr") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.viBox.setImageResource(if (language == "vi") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
        binding.thBox.setImageResource(if (language == "th") R.drawable.ic_language_selected else R.drawable.ic_language_not_selected)
    }

    companion object {
        fun setLocale(activity: Activity, languageCode: String) {
            val arr = languageCode.split("-r")
            val locale = if (arr.size == 1) {
                Locale(arr[0])
            } else {
                Locale(arr[0], arr[1])
            }
            Locale.setDefault(locale)
            val resources = activity.resources
            val config: Configuration = resources.configuration
            config.setLocale(locale)
            resources.updateConfiguration(config, resources.displayMetrics)
        }

        const val ACTION_LANGUAGE_CHANGED = "ACTION_LANGUAGE_CHANGED"
    }
}