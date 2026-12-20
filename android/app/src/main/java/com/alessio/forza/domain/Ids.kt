package com.alessio.forza.domain

import java.nio.ByteBuffer
import java.security.MessageDigest
import java.util.UUID

object Ids {
    // Lowercase UUID v4, the format the backend accepts
    fun random(): String = UUID.randomUUID().toString()

    // UUID v5 (RFC 4122, SHA-1): the same input always gives the same id. A steps day is v5(user, "<date>|<source>")
    fun v5(namespace: String, name: String): String {
        val ns = UUID.fromString(namespace)
        val md = MessageDigest.getInstance("SHA-1")
        md.update(ByteBuffer.allocate(16).putLong(ns.mostSignificantBits).putLong(ns.leastSignificantBits).array())
        md.update(name.toByteArray(Charsets.UTF_8))
        val h = md.digest().copyOf(16)
        h[6] = ((h[6].toInt() and 0x0f) or 0x50).toByte()
        h[8] = ((h[8].toInt() and 0x3f) or 0x80).toByte()
        val bb = ByteBuffer.wrap(h)
        return UUID(bb.long, bb.long).toString()
    }

    fun stepsDayId(userId: String, data: String, origine: String) = v5(userId, "$data|$origine")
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