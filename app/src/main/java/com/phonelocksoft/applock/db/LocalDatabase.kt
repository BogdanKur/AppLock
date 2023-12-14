package com.phonelocksoft.applock.db

import android.content.Context
import androidx.core.content.edit
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.phonelocksoft.applock.model.Intruder
import com.phonelocksoft.applock.model.LockFrequency
import com.phonelocksoft.applock.model.LockType
import com.phonelocksoft.applock.model.RatingStatus
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.Locale
import javax.inject.Inject

class LocalDatabase @Inject constructor(
    @ApplicationContext private val context: Context
) {
    private val prefs = context.getSharedPreferences("prefs", Context.MODE_PRIVATE)
    private val defaultLockedApps = context.getDefaultLockedApps()

    fun resetPassword() {
        prefs.edit {
            putString("lockType", "")
            putString("key", "")
            putString("pin", "")
        }
    }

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

    fun isPinExists() = prefs.getString("pin", "")!!.isNotEmpty()
    fun getPinCode() = prefs.getString("pin", "")!!

    fun isGraphicKeyExists() = prefs.getString("key", "")!!.isNotEmpty()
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

    fun setLockedApps(apps: List<String>) {
        prefs.edit { putString("lockedApps", Gson().toJson(apps)) }
    }

    fun getLockedApps(): List<String> {
        return try {
            Gson().fromJson(
                prefs.getString("lockedApps", Gson().toJson(defaultLockedApps)),
                object : TypeToken<List<String>>() {}.type
            )
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun setInstalledApps(apps: List<String>) {
        prefs.edit { putString("installedApps", Gson().toJson(apps)) }
    }

    fun getInstalledApps(): List<String> {
        return try {
            Gson().fromJson(
                prefs.getString("installedApps", ""),
                object : TypeToken<List<String>>() {}.type
            )
        } catch (e: Exception) {
            e.printStackTrace()
            emptyList()
        }
    }

    fun isAppActivated() = prefs.getBoolean("isAppActivated", false)
    fun setAppActivated(f: Boolean) {
        prefs.edit { putBoolean("isAppActivated", f) }
    }

    fun isUseBiometric() = prefs.getBoolean("isUseBiometric", false)
    fun setUseBiometric(f: Boolean) {
        prefs.edit { putBoolean("isUseBiometric", f) }
    }

    fun isFirstStart() = prefs.getBoolean("firstStart", true)
    fun setFirstStart() {
        prefs.edit { putBoolean("firstStart", false) }
    }

    fun isInitCompleted() = prefs.getBoolean("initCompleted", false)
    fun setInitCompleted() {
        prefs.edit { putBoolean("initCompleted", true) }
    }

    fun getLanguage(): String {
        return prefs.getString("language", null) ?: Locale.getDefault().language
    }

    fun setLanguage(language: String) {
        prefs.edit { putString("language", language) }
    }

    fun setAdminEnabled(f: Boolean) {
        prefs.edit { putBoolean("adminEnabled", f) }
    }

    fun getAdminEnabled() = prefs.getBoolean("adminEnabled", false)

    fun setAdminConfigured(f: Boolean) {
        prefs.edit { putBoolean("adminConfigured", f) }
    }

    fun getAdminConfigured() = prefs.getBoolean("adminConfigured", false)

    fun getLockFrequency() = LockFrequency.fromValue(prefs.getString("lockFrequency", "")!!)
    fun setLockFrequency(frequency: LockFrequency) {
        prefs.edit {
            putString("lockFrequency", frequency.value)
        }
    }

    fun getLastLockTime() = prefs.getLong("lastLockTime", 0L)
    fun updateLastLockTime() {
        prefs.edit {
            putLong("lastLockTime", System.currentTimeMillis())
        }
    }

    fun getRatingStatus() = RatingStatus.fromValue(prefs.getString("ratingStatus", "")!!)
    fun setRatingStatus(ratingStatus: RatingStatus) {
        prefs.edit {
            putString("ratingStatus", ratingStatus.value)
        }
    }

    fun getRatingShowTime() = prefs.getLong("ratingShowTime", 0L)
    fun updateRatingShowTime() {
        prefs.edit {
            putLong("ratingShowTime", System.currentTimeMillis())
        }
    }

    fun setAutoLockNewApps(f: Boolean) {
        prefs.edit { putBoolean("autoLockNewApps", f) }
    }

    fun getAutoLockNewApps() = prefs.getBoolean("autoLockNewApps", true)

    fun setPasswordVibration(f: Boolean) {
        prefs.edit { putBoolean("passwordVibration", f) }
    }

    fun getPasswordVibration() = prefs.getBoolean("passwordVibration", true)

    fun setPasswordErrorVibration(f: Boolean) {
        prefs.edit { putBoolean("passwordErrorVibration", f) }
    }

    fun getPasswordErrorVibration() = prefs.getBoolean("passwordErrorVibration", true)

    fun setFakeErrorEnabled(f: Boolean) {
        prefs.edit { putBoolean("fakeErrorEnabled", f) }
    }

    fun getFakeErrorEnabled() = prefs.getBoolean("fakeErrorEnabled", false)

    fun setInvisibleLinesEnabled(f: Boolean) {
        prefs.edit { putBoolean("invisibleLinesEnabled", f) }
    }

    fun getInvisibleLinesEnabled() = prefs.getBoolean("invisibleLinesEnabled", false)

    fun setRandomKeyboardEnabled(f: Boolean) {
        prefs.edit { putBoolean("randomKeyboardEnabled", f) }
    }

    fun getRandomKeyboardEnabled() = prefs.getBoolean("randomKeyboardEnabled", false)

    fun setIntruderSelfieEnabled(f: Boolean) {
        prefs.edit { putBoolean("intruderSelfie", f) }
    }

    fun getIntruderSelfieEnabled() = prefs.getBoolean("intruderSelfie", false)

    fun setIntruderErrorsCount(count: Int) {
        prefs.edit { putInt("intruderErrorsCount", count) }
    }

    fun getIntruderErrorsCount() = prefs.getInt("intruderErrorsCount", 3)

    fun getIntruders(): List<Intruder> {
        return try {
            Gson().fromJson(
                prefs.getString("intruders", "")!!,
                object : TypeToken<List<Intruder>>() {}.type
            )
        } catch (e: Exception) {
            emptyList()
        }
    }

    fun setIntruders(list: List<Intruder>) {
        prefs.edit {
            putString("intruders", Gson().toJson(list))
        }
    }

    fun setIntruderDialogEnabled(f: Boolean) {
        prefs.edit { putBoolean("intruderDialog", f) }
    }

    fun getIntruderDialogEnabled() = prefs.getBoolean("intruderDialog", false)

    fun setIntruderGalleryEnabled(f: Boolean) {
        prefs.edit { putBoolean("intruderGallery", f) }
    }

    fun getIntruderGalleryEnabled() = prefs.getBoolean("intruderGallery", false)

    fun getLockedTimesCount(): Long = prefs.getLong("lockedTimesCount", 0L)
    fun getLockedTimesLastCount(): Long = prefs.getLong("lockedTimesLastCount", 0L)

    fun increaseLockTimes() {
        prefs.edit {
            putLong("lockedTimesCount", getLockedTimesCount() + 1)
            putLong("lockedTimesLastCount", getLockedTimesLastCount() + 1)
        }
    }

    fun dropLockTimes() {
        prefs.edit {
            putLong("lockedTimesLastCount", -1L)
        }
    }

    fun isDebitEventTracked(): Boolean = prefs.getBoolean("isDebitEventTracked", false)
    fun setDebitEventTracked() {
        prefs.edit {
            putBoolean("isDebitEventTracked", true)
        }
    }
}