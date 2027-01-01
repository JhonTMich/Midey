package com.midey.app.domain

/** Si [candidate] ("v0.10.0") es posterior a [current] ("0.9.2"). Lo que no sea un número de versión no cuenta. */
fun isNewerVersion(candidate: String, current: String): Boolean {
    val new = versionParts(candidate) ?: return false
    val old = versionParts(current) ?: return false
    for (i in 0 until maxOf(new.size, old.size)) {
        val difference = new.getOrElse(i) { 0 }.compareTo(old.getOrElse(i) { 0 })
        if (difference != 0) return difference > 0
    }
    return false
}

private fun versionParts(version: String): List<Int>? =
    version.removePrefix("v").split('.').map { it.toIntOrNull() ?: return null }
