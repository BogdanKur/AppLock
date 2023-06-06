package com.phonelocksoft.applock.utils

import android.widget.TextView
import androidx.core.view.isVisible

fun setupBackText(backText: TextView, mainText: TextView) {
    val loc1 = IntArray(2)
    backText.getLocationOnScreen(loc1)
    val loc2 = IntArray(2)
    mainText.getLocationOnScreen(loc2)

    backText.isVisible = loc1[0] + backText.width + 50 < loc2[0]
}