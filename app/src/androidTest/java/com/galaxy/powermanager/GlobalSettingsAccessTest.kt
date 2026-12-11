package com.galaxy.powermanager

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.galaxy.powermanager.data.GlobalSettingsAccess
import com.galaxy.powermanager.data.ManagedSetting
import com.galaxy.powermanager.data.SettingsBackupStore
import com.galaxy.powermanager.data.SettingsRepository
import com.galaxy.powermanager.data.SharedPrefsKeyValueStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Runs on a real device. Tests that write settings are skipped unless
 * WRITE_SECURE_SETTINGS was granted (adb shell pm grant com.galaxy.powermanager
 * android.permission.WRITE_SECURE_SETTINGS). Every test restores the original values.
 */
@RunWith(AndroidJUnit4::class)
class GlobalSettingsAccessTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val access = GlobalSettingsAccess(context)

    private fun newRepo(): SettingsRepository {
        val prefs = context.getSharedPreferences("instrumentation_backup", 0)
        prefs.edit().clear().commit()
        return SettingsRepository(access, SettingsBackupStore(SharedPrefsKeyValueStore(prefs)))
    }

    @Test fun readsDoNotThrow() {
        ManagedSetting.entries.forEach { access.read(it.key) }
    }

    @Test(expected = IllegalArgumentException::class)
    fun nonAllowListedKey_isRejected() {
        access.read("adb_enabled")
    }

    @Test fun withoutPermission_enableFails() {
        assumeTrue(!access.hasWritePermission())
        assertFalse(newRepo().enable(ManagedSetting.CPU_PERFORMANCE_RESTRICTION).success)
    }

    @Test fun enableAndRestore_roundTrip() {
        assumeTrue(access.hasWritePermission())
        val repo = newRepo()
        ManagedSetting.entries.forEach { s ->
            val before = access.read(s.key)
            val r = repo.enable(s)
            assertTrue(r.toString(), r.success)
            assertEquals(s.enabledValue, access.read(s.key))
            val back = repo.restore(s)
            assertTrue(back.toString(), back.success)
            assertEquals(before, access.read(s.key))
        }
    }
}
