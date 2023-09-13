package com.phonelocksoft.applock.model

data class Intruder(
    val uuid: String,
    val image: String,
    val appIcon: String,
    val appName: String,
    val timestamp: Long,
    val count: Int
) {
    var expanded = false
    var selected = false
}
