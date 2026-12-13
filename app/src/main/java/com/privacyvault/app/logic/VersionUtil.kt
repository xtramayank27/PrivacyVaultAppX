package com.privacyvault.app.logic

object VersionUtil {
    fun parse(v: String): List<Int> {
        val clean = v.trim().removePrefix("v").removePrefix("V").substringBefore('-').substringBefore('+')
        return clean.split('.').map { part -> part.takeWhile { it.isDigit() }.toIntOrNull() ?: 0 }
    }

    /** True when [latest] (e.g. a GitHub tag "v1.4") is a higher version than [current] (e.g. "1.3"). */
    fun isNewer(latest: String, current: String): Boolean {
        val a = parse(latest)
        val b = parse(current)
        for (i in 0 until maxOf(a.size, b.size)) {
            val x = a.getOrElse(i) { 0 }
            val y = b.getOrElse(i) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
