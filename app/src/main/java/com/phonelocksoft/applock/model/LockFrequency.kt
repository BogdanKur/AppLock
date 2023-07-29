package com.phonelocksoft.applock.model

enum class LockFrequency(val value: String) {
    AFTER_EXIT("AFTER_EXIT"),
    AFTER_LOCK("AFTER_LOCK"),
    SECONDS_30("SECONDS_30"),
    MINUTE_1("MINUTE_1"),
    MINUTES_5("MINUTES_5"),
    MINUTES_10("MINUTES_10"),
    MINUTES_15("MINUTES_15");

    companion object {
        fun fromValue(value: String): LockFrequency {
            return values().firstOrNull { it.value == value } ?: AFTER_EXIT
        }
    }
}