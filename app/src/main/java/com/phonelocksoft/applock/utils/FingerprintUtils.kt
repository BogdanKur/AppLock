package com.phonelocksoft.applock.utils

import android.content.Context
import android.hardware.fingerprint.FingerprintManager


fun Context.isFingerprintAvailable(): Boolean {
    val fingerprintManager = getSystemService(Context.FINGERPRINT_SERVICE) as FingerprintManager
    return if (!fingerprintManager.isHardwareDetected) {
        false
    } else fingerprintManager.hasEnrolledFingerprints()
}