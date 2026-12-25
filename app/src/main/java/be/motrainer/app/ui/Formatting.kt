package be.motrainer.app.ui

import java.net.URI

/** « https://www.vlaanderen.be/huren » devient « vlaanderen.be ». */
fun sourceHost(url: String): String {
    val host = runCatching { URI(url).host }.getOrNull()
    return host?.removePrefix("www.")?.takeIf { it.isNotBlank() } ?: url
}

/** « 2026-12-24 » devient « 24/12/2026 », le format utilisé en Belgique. */
fun formatDate(iso: String): String {
    val parts = iso.split("-")
    if (parts.size != 3 || parts.any { part -> part.isEmpty() || !part.all { it.isDigit() } }) return iso
    val (year, month, day) = parts
    return "$day/$month/$year"
}
