package com.galaxy.powermanager.permission

import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import rikka.shizuku.Shizuku
import java.util.concurrent.TimeUnit

enum class ShizukuState {
    NOT_INSTALLED,
    NOT_RUNNING,
    /** Shizuku older than v11 has a different API and is not supported. */
    UNSUPPORTED_VERSION,
    PERMISSION_REQUIRED,
    /** The user chose "Deny and don't ask again" in Shizuku. */
    PERMISSION_DENIED,
    READY,
}

sealed interface GrantResult {
    data object Granted : GrantResult
    data class Failed(val reason: String) : GrantResult
}

/**
 * Method B: uses Shizuku (running with shell or root identity) to run exactly one fixed
 * command: `pm grant <this package> android.permission.WRITE_SECURE_SETTINGS`.
 * No other command can be executed through this class. After the grant succeeds,
 * the app does not need Shizuku anymore.
 */
class ShizukuManager(context: Context) {
    private val appContext = context.applicationContext

    fun isInstalled(): Boolean = try {
        appContext.packageManager.getPackageInfo(SHIZUKU_PACKAGE, 0)
        true
    } catch (_: PackageManager.NameNotFoundException) {
        false
    }

    fun state(): ShizukuState {
        val running = try { Shizuku.pingBinder() } catch (_: Throwable) { false }
        if (!running) return if (isInstalled()) ShizukuState.NOT_RUNNING else ShizukuState.NOT_INSTALLED
        return try {
            when {
                Shizuku.isPreV11() -> ShizukuState.UNSUPPORTED_VERSION
                Shizuku.checkSelfPermission() == PackageManager.PERMISSION_GRANTED -> ShizukuState.READY
                Shizuku.shouldShowRequestPermissionRationale() -> ShizukuState.PERMISSION_DENIED
                else -> ShizukuState.PERMISSION_REQUIRED
            }
        } catch (_: Throwable) {
            ShizukuState.NOT_RUNNING
        }
    }

    /** Shows Shizuku's permission dialog. [onResult] is called on the main thread. */
    fun requestPermission(onResult: (Boolean) -> Unit) {
        val listener = object : Shizuku.OnRequestPermissionResultListener {
            override fun onRequestPermissionResult(requestCode: Int, grantResult: Int) {
                if (requestCode != REQUEST_CODE) return
                Shizuku.removeRequestPermissionResultListener(this)
                onResult(grantResult == PackageManager.PERMISSION_GRANTED)
            }
        }
        try {
            Shizuku.addRequestPermissionResultListener(listener)
            Shizuku.requestPermission(REQUEST_CODE)
        } catch (_: Throwable) {
            Shizuku.removeRequestPermissionResultListener(listener)
            onResult(false)
        }
    }

    suspend fun grantWriteSecureSettings(): GrantResult = withContext(Dispatchers.IO) {
        if (state() != ShizukuState.READY) return@withContext GrantResult.Failed("Shizuku is not ready: ${state()}")
        val command = arrayOf("pm", "grant", appContext.packageName, PermissionManager.PERMISSION)
        try {
            // Shizuku.newProcess is private since API 13 but still the documented way
            // for a one-off shell command; it is called via reflection.
            val method = Shizuku::class.java.getDeclaredMethod(
                "newProcess",
                Array<String>::class.java,
                Array<String>::class.java,
                String::class.java,
            ).apply { isAccessible = true }
            val process = method.invoke(null, command, null, null) as Process
            val stdout = process.inputStream.bufferedReader().readText().trim()
            val stderr = process.errorStream.bufferedReader().readText().trim()
            val finished = process.waitFor(15, TimeUnit.SECONDS)
            val exit = if (finished) process.exitValue() else -1
            if (!finished) process.destroy()

            if (PermissionManager.hasWriteSecureSettings(appContext)) {
                GrantResult.Granted
            } else {
                GrantResult.Failed(
                    buildString {
                        append("pm grant exit=").append(exit)
                        if (stderr.isNotEmpty()) append("\n").append(stderr)
                        if (stdout.isNotEmpty()) append("\n").append(stdout)
                    }
                )
            }
        } catch (e: Throwable) {
            val cause = (e as? java.lang.reflect.InvocationTargetException)?.targetException ?: e
            GrantResult.Failed("${cause.javaClass.simpleName}: ${cause.message ?: ""}")
        }
    }

    fun addBinderListeners(onChanged: () -> Unit): () -> Unit {
        val received = Shizuku.OnBinderReceivedListener { onChanged() }
        val dead = Shizuku.OnBinderDeadListener { onChanged() }
        Shizuku.addBinderReceivedListenerSticky(received)
        Shizuku.addBinderDeadListener(dead)
        return {
            Shizuku.removeBinderReceivedListener(received)
            Shizuku.removeBinderDeadListener(dead)
        }
    }

    companion object {
        const val SHIZUKU_PACKAGE = "moe.shizuku.privileged.api"
        const val SHIZUKU_URL = "https://shizuku.rikka.app/"
        private const val REQUEST_CODE = 4021
    }
}
