package com.codesun.sungrab.core.security

import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Local-only ring buffer for optional debug diagnostics.
 * Logs never leave the device unless the user explicitly copies or shares a report.
 */
object DiagnosticLogger {
    private const val MAX_ENTRIES = 120
    private val entries = ArrayDeque<String>()
    private val formatter = SimpleDateFormat("HH:mm:ss", Locale.US)

    @Volatile
    var enabled: Boolean = false

    @Synchronized
    fun log(tag: String, message: String) {
        if (!enabled && tag != "ERROR" && tag != "ENGINE") return
        val timestamp = formatter.format(Date())
        if (entries.size >= MAX_ENTRIES) entries.removeFirst()
        entries.addLast("[$timestamp][$tag] $message")
    }

    @Synchronized
    fun dump(): String {
        if (entries.isEmpty()) return "No diagnostic log entries recorded yet."
        return entries.joinToString("\n")
    }

    @Synchronized
    fun clear() {
        entries.clear()
    }
}
