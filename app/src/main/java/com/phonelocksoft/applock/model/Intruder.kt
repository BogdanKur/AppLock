package com.phonelocksoft.applock.model

data class Intruder(
    val image: String,
    val appIcon: String,
    val appName: String,
    val timestamp: Long,
    val count: Int
)
