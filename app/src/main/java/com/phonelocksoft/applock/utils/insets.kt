package com.phonelocksoft.applock.utils

import android.annotation.SuppressLint
import android.graphics.Rect
import android.view.View
import androidx.constraintlayout.widget.ConstraintLayout
import androidx.core.graphics.Insets
import androidx.core.view.*
import com.google.android.material.internal.ViewUtils.requestApplyInsetsWhenAttached

private const val TAG = "insets"

@SuppressLint("RestrictedApi")
fun View.doOnApplyWindowInsets(block: (View, WindowInsetsCompat, Rect) -> WindowInsetsCompat) {

    val initialPadding = recordInitialPaddingForView(this)

    ViewCompat.setOnApplyWindowInsetsListener(this) { v, insets ->
        block(v, insets, initialPadding)
    }
    val instantInsets = ViewCompat.getRootWindowInsets(this)
    instantInsets?.let {
        block(this, it, initialPadding)
    }

    requestApplyInsetsWhenAttached(this)
}

private fun recordInitialPaddingForView(view: View) =
    Rect(view.paddingLeft, view.paddingTop, view.paddingRight, view.paddingBottom)

fun View.addTopAndBottomPaddings() {
    doOnApplyWindowInsets { view, insets, rect ->
        view.updatePadding(
            top = rect.top + insets.getInsets(WindowInsetsCompat.Type.statusBars()).top,
            bottom = rect.bottom + insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
        )
        insets
    }
}

fun View.addBottomNavigationMargin(
    targetView: View = this,
    excludeInsets: Boolean = true
) {
    doOnApplyWindowInsets { _, insets, _ ->
        targetView.isVisible = !insets.isVisible(WindowInsetsCompat.Type.ime())

        targetView.post {
            targetView.updateLayoutParams<ConstraintLayout.LayoutParams> {
                bottomMargin = insets.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom
            }
        }

        if (excludeInsets) {
            insets.exclude(WindowInsetsCompat.Type.navigationBars())
        } else {
            insets
        }
    }
}

fun WindowInsetsCompat.exclude(flags: Int) =
    WindowInsetsCompat.Builder(this)
        .setInsets(flags, Insets.of(Rect())).build()

fun View.isKeyboardVisible(): Boolean {
    val insets = ViewCompat.getRootWindowInsets(this) ?: return false
    return insets.isVisible(WindowInsetsCompat.Type.ime())
}