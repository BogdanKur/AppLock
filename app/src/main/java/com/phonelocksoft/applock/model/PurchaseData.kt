package com.phonelocksoft.applock.model

import com.revenuecat.purchases.Package

data class PurchaseData(
    val freeDays: Int,
    val payTime: PurchasePayTime,
    val price: Double,
    val priceString: String,
    val googlePackage: Package
)
