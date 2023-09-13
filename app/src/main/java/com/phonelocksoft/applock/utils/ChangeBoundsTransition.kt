package com.phonelocksoft.applock.utils

import android.content.Context
import android.util.AttributeSet
import androidx.transition.ChangeBounds
import androidx.transition.TransitionSet

class ChangeBoundsTransition : TransitionSet {
    constructor() {
        init()
    }
    constructor(context: Context, attrs: AttributeSet) : super(context, attrs) {
        init()
    }
    private fun init() {
        ordering = ORDERING_SEQUENTIAL
        duration = ChangeBoundsTransition.duration
        addTransition(ChangeBounds())
    }

    companion object {
        const val duration = 200L
    }
}