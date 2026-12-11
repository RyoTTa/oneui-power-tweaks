package com.galaxy.powermanager.data

import android.content.Context
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Small local log for troubleshooting (kept on the device only, never sent anywhere).
 * Written only when something happens (user action, tile, boot); there is no polling.
 */
object DebugLog {
    private const val FILE_NAME = "debug.log"
    private const val MAX_LINES = 300
    private val lock = Any()

    fun add(context: Context, message: String) {
        val time = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US).format(Date())
        synchronized(lock) {
            val file = file(context)
            val lines = (if (file.exists()) file.readLines() else emptyList()) + "$time  $message"
            file.writeText(lines.takeLast(MAX_LINES).joinToString("\n", postfix = "\n"))
        }
    }

    fun read(context: Context): List<String> = synchronized(lock) {
        val file = file(context)
        if (file.exists()) file.readLines().filter { it.isNotBlank() } else emptyList()
    }

    fun clear(context: Context) = synchronized(lock) { file(context).delete(); Unit }

    private fun file(context: Context) = File(context.applicationContext.filesDir, FILE_NAME)
}
