package com.galaxy.powermanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class SettingsRepositoryTest {
    private val CPU = ManagedSetting.CPU_PERFORMANCE_RESTRICTION
    private val BG = ManagedSetting.BACKGROUND_DATA_RETENTION

    private lateinit var access: FakeSettingsAccess
    private lateinit var kv: InMemoryKeyValueStore
    private lateinit var repo: SettingsRepository

    private fun build(initial: Map<String, String> = emptyMap(), permission: Boolean = true) {
        access = FakeSettingsAccess(permission, initial)
        kv = InMemoryKeyValueStore()
        repo = SettingsRepository(access, SettingsBackupStore(kv), clock = { 1000L })
    }

    @Before fun setUp() = build(mapOf(CPU.key to "0,0", BG.key to "1"))

    @Test fun allowList_containsOnlyTheTwoKeys() {
        assertEquals(setOf("restricted_device_performance", "low_power_back_data_off"), ManagedSetting.allowedKeys)
        assertEquals("1,1", CPU.enabledValue)
        assertEquals("0", BG.enabledValue)
    }

    @Test fun enable_writesValue_andVerifies() {
        val r = repo.enable(CPU)
        assertTrue(r.success)
        assertEquals("1,1", access.values[CPU.key])
        assertEquals("1,1", r.actualValue)
        assertTrue(repo.snapshot(CPU).isEnabled)
    }

    @Test fun settingsAreIndependent() {
        repo.enable(CPU)
        assertEquals("1", access.values[BG.key])
        assertFalse(repo.snapshot(BG).isEnabled)
        repo.enable(BG)
        repo.restore(CPU)
        assertEquals("0,0", access.values[CPU.key])
        assertEquals("0", access.values[BG.key])
    }

    @Test fun enable_backsUpOriginal_onlyOnce() {
        repo.enable(CPU)
        access.values[CPU.key] = "2,2" // changed externally
        repo.enable(CPU)
        val backup = repo.snapshot(CPU).backup
        assertNotNull(backup)
        assertTrue(backup!!.existed)
        assertEquals("0,0", backup.originalValue)
    }

    @Test fun restore_restoresOriginalValue() {
        repo.enable(CPU)
        val r = repo.restore(CPU)
        assertTrue(r.success)
        assertEquals("0,0", access.values[CPU.key])
        assertTrue(repo.snapshot(CPU).isAtOriginal)
    }

    @Test fun restore_deletesSetting_whenItDidNotExist() {
        build(emptyMap())
        repo.enable(BG)
        assertEquals("0", access.values[BG.key])
        val r = repo.restore(BG)
        assertTrue(r.success)
        assertEquals(Note.DELETED, r.note)
        assertFalse(access.values.containsKey(BG.key))
        assertNull(repo.snapshot(BG).currentValue)
    }

    @Test fun repeatedEnableRestoreCycles_keepFirstBackup() {
        build(mapOf(CPU.key to "0,0"))
        repeat(3) {
            repo.enable(CPU)
            repo.restore(CPU)
        }
        assertEquals("0,0", access.values[CPU.key])
        assertEquals("0,0", repo.snapshot(CPU).backup!!.originalValue)
    }

    @Test fun restore_withoutBackup_doesNothing() {
        val r = repo.restore(CPU)
        assertTrue(r.success)
        assertEquals(Note.NO_BACKUP, r.note)
        assertEquals(0, access.writes)
    }

    @Test fun restore_whenOriginalEqualsEnabled_reportsIt() {
        build(mapOf(CPU.key to "1,1"))
        repo.enable(CPU) // already enabled, still backs up
        val r = repo.restore(CPU)
        assertTrue(r.success)
        assertEquals(Note.ORIGINAL_EQUALS_ENABLED, r.note)
        assertEquals("1,1", access.values[CPU.key])
    }

    @Test fun noPermission_failsWithoutWriting_orBackingUp() {
        build(mapOf(CPU.key to "0,0"), permission = false)
        val r = repo.enable(CPU)
        assertFalse(r.success)
        assertEquals(Failure.NO_PERMISSION, r.failure)
        assertEquals("0,0", access.values[CPU.key])
        assertNull(repo.snapshot(CPU).backup)
    }

    @Test fun securityException_isReported() {
        access.throwSecurityOnWrite = true
        val r = repo.enable(CPU)
        assertFalse(r.success)
        assertEquals(Failure.SECURITY_EXCEPTION, r.failure)
    }

    @Test fun verifyMismatch_whenSystemOverridesValue() {
        access.overrides[CPU.key] = "0,0"
        val r = repo.enable(CPU)
        assertFalse(r.success)
        assertEquals(Failure.VERIFY_MISMATCH, r.failure)
        assertEquals("0,0", r.actualValue)
    }

    @Test fun profile_partialFailure_isVisiblePerSetting() {
        access.overrides[BG.key] = "1"
        val results = repo.applyProfile(PowerProfile.CUSTOM_POWER_SAVING, emptyMap())
        assertEquals(2, results.size)
        assertTrue(results.first { it.setting == CPU }.success)
        assertFalse(results.first { it.setting == BG }.success)
        assertEquals(PowerProfile.CUSTOM, repo.detectProfile())
    }

    @Test fun detectProfile_followsActualValues() {
        assertEquals(PowerProfile.ORIGINAL, repo.detectProfile())
        repo.applyProfile(PowerProfile.CUSTOM_POWER_SAVING, emptyMap())
        assertEquals(PowerProfile.CUSTOM_POWER_SAVING, repo.detectProfile())
        repo.restore(BG)
        assertEquals(PowerProfile.CUSTOM, repo.detectProfile())
        repo.restoreAll()
        assertEquals(PowerProfile.ORIGINAL, repo.detectProfile())
        assertEquals("0,0", access.values[CPU.key])
        assertEquals("1", access.values[BG.key])
    }

    @Test fun detectProfile_externalChange_isNotOriginal() {
        repo.enable(CPU)
        repo.restore(CPU)
        access.values[CPU.key] = "5,5" // changed by the system after restore
        assertEquals(PowerProfile.CUSTOM, repo.detectProfile())
    }

    @Test fun customProfile_appliesTargets() {
        repo.applyProfile(PowerProfile.CUSTOM, mapOf(CPU to false, BG to true))
        assertEquals("0,0", access.values[CPU.key])
        assertEquals("0", access.values[BG.key])
    }

    @Test fun readFailure_isShownInSnapshot() {
        val failing = object : SettingsAccess by access {
            override fun read(key: String): String? = throw SecurityException("not readable")
        }
        val r = SettingsRepository(failing, SettingsBackupStore(kv))
        val snap = r.snapshot(CPU)
        assertNotNull(snap.readError)
        assertFalse(snap.isEnabled)
        assertEquals(Failure.SECURITY_EXCEPTION, r.enable(CPU).failure)
    }

    @Test fun forgetBackup_clearsIt() {
        repo.enable(CPU)
        repo.restore(CPU)
        repo.forgetBackup(CPU)
        assertNull(repo.snapshot(CPU).backup)
    }
}
