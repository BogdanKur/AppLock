package com.phonelocksoft.applock.db

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phonelocksoft.applock.model.LockType
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject

class LocalDatabase @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)

    fun setGraphicKey(key: List<Int>) {
        prefs.edit {
            putString("lockType", LockType.KEY.value)
            putString("key", Gson().toJson(key))
        }
    }

    fun setPinCode(code: String) {
        prefs.edit {
            putString("lockType", LockType.PIN.value)
            putString("pin", code)
        }
    }

    fun getPasswordType(): LockType? {
        return when (prefs.getString("lockType", "")) {
            LockType.PIN.value -> LockType.PIN
            LockType.KEY.value -> LockType.KEY
            else -> null
        }
    }

    fun getPinCode() = prefs.getString("pin", "")
    fun getGraphicKey(): List<Int> =
        Gson().fromJson(prefs.getString("key", ""), object : TypeToken<List<Int>>() {}.type)

    fun setControlQuestion(question: String, answer: String) {
        prefs.edit {
            putString("controlQuestion", question)
            putString("controlAnswer", answer)
        }
    }

    fun getControlQuestion(): Pair<String, String> {
        return Pair(
            prefs.getString("controlQuestion", "")!!,
            prefs.getString("controlAnswer", "")!!
        )
    }
}