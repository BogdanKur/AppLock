package com.phonelocksoft.applock.utils

import android.content.Context
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import android.widget.EditText
import com.google.android.material.textfield.TextInputLayout

fun View.hideKeyboard() {
    val imm =
        context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager
    imm.hideSoftInputFromWindow(windowToken, 0)
}

fun TextInputLayout.getText() = editText!!.text.toString()

fun EditText.addFocusListener(onFocusChanged: (Boolean) -> Unit = {}) {
    setOnFocusChangeListener { _, hasFocus ->
        onFocusChanged(hasFocus)
        if (!isFocused) {
            hideKeyboard()
        }
    }
}

fun List<EditText>.addFocusListeners(onFocusAcquired: () -> Unit = {}) {
    for (editText in this) {
        editText.setOnFocusChangeListener { _, hasFocus ->
            if (hasFocus) {
                onFocusAcquired()
            }
            if (!any { it.isFocused }) {
                editText.hideKeyboard()
            }
        }
    }
}

fun EditText.onActionDone(func: () -> Unit) {
    setOnEditorActionListener { _, actionId, _ ->

        if (actionId == EditorInfo.IME_ACTION_DONE) {
            func()
        }
        actionId == EditorInfo.IME_ACTION_DONE
    }
}

fun EditText.onActionNext(func: () -> Unit) {
    setOnEditorActionListener { _, actionId, _ ->

        if (actionId == EditorInfo.IME_ACTION_NEXT) {
            func()
        }
        actionId == EditorInfo.IME_ACTION_NEXT
    }
}