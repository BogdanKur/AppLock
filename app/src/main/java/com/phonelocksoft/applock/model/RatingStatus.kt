package com.phonelocksoft.applock.model

enum class RatingStatus(val value: String) {
    FIRST_SHOW("FIRST_SHOW"),
    REPEAT_SHOW("REPEAT_SHOW"),
    REPEAT_FIVE_STARS_SHOW("REPEAT_FIVE_STARS_SHOW"),
    NOT_SHOW("NOT_SHOW");

    companion object {
        fun fromValue(value: String): RatingStatus {
            return values()
                .firstOrNull { it.value == value } ?: FIRST_SHOW
        }
    }
}