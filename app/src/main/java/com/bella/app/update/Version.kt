package com.bella.app.update

/** Compares release tags like "v0.2.0-android" with installed versions like "0.1.1". */
object Version {

    fun parts(raw: String): List<Int> =
        Regex("\\d+").findAll(raw).map { it.value.toInt() }.toList()

    fun isNewer(latest: String, current: String): Boolean {
        val a = parts(latest)
        val b = parts(current)
        val size = maxOf(a.size, b.size)
        for (index in 0 until size) {
            val x = a.getOrElse(index) { 0 }
            val y = b.getOrElse(index) { 0 }
            if (x != y) return x > y
        }
        return false
    }
}
