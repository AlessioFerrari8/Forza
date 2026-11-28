package com.alessio.forza.domain

import java.util.UUID

object Ids {
    // Lowercase UUID v4, the format the backend accepts
    fun random(): String = UUID.randomUUID().toString()
}

object Units {
    const val LB_PER_KG = 2.2046226218

    fun toDisplay(kg: Double, lb: Boolean) = if (lb) kg * LB_PER_KG else kg
    fun fromDisplay(v: Double, lb: Boolean) = if (lb) v / LB_PER_KG else v

    // Step on the +/- button in the session: 2.5 kg or 5 lb
    fun step(lb: Boolean) = if (lb) 5.0 else 2.5

    fun format(v: Double, decimals: Int = 1): String {
        val r = Math.round(v * 10.0.pow(decimals)) / 10.0.pow(decimals)
        return if (r == Math.floor(r)) r.toLong().toString() else "%.${decimals}f".format(java.util.Locale.ROOT, r)
            .trimEnd('0').trimEnd('.')
    }

    private fun Double.pow(n: Int) = Math.pow(this, n.toDouble())
}