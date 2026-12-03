package com.bluetooth.gamepad.settings

import android.content.Context

class ReleaseNotes(val version: String, val date: String?, val items: List<String>)

private const val CHANGELOG_ASSET = "changelog.txt"
private val HEADING = Regex("""^##\s+(\S+)(?:\s+\((.+)\))?$""")

// "## version (date)" starts a release and each "- text" line under it is one change; everything else is ignored.
fun parseChangelog(text: String): List<ReleaseNotes> {
    val releases = mutableListOf<ReleaseNotes>()
    var heading: MatchResult? = null
    var items = mutableListOf<String>()
    fun finish() {
        heading?.let { releases += ReleaseNotes(it.groupValues[1], it.groupValues[2].ifEmpty { null }, items) }
        items = mutableListOf()
    }
    text.lineSequence().map { it.trim() }.forEach { line ->
        when {
            line.startsWith("## ") -> {
                finish()
                heading = HEADING.find(line)
            }
            line.startsWith("- ") && heading != null -> line.removePrefix("- ").trim().takeIf { it.isNotEmpty() }?.let { items += it }
        }
    }
    finish()
    return releases
}

// Shown once after an update; a fresh install has nothing to compare against, so it shows nothing.
fun whatsNewToShow(lastSeenVersion: String, currentVersion: String, releases: List<ReleaseNotes>): ReleaseNotes? {
    if (lastSeenVersion.isEmpty() || lastSeenVersion == currentVersion) return null
    return releases.firstOrNull { it.version == currentVersion }?.takeIf { it.items.isNotEmpty() }
}

fun readChangelog(context: Context): List<ReleaseNotes> = try {
    parseChangelog(context.assets.open(CHANGELOG_ASSET).bufferedReader().use { it.readText() })
} catch (_: Exception) {
    emptyList()
}
