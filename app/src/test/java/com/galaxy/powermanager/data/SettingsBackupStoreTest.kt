package com.galaxy.powermanager.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsBackupStoreTest {
    private val s = ManagedSetting.CPU_PERFORMANCE_RESTRICTION

    @Test fun saveIfAbsent_doesNotOverwrite() {
        val store = SettingsBackupStore(InMemoryKeyValueStore())
        assertTrue(store.saveIfAbsent(s, "0,0", 1))
        assertFalse(store.saveIfAbsent(s, "1,1", 2))
        val e = store.get(s)!!
        assertEquals("0,0", e.originalValue)
        assertEquals(1L, e.capturedAtMillis)
    }

    @Test fun nullValue_isStoredAsNotExisting() {
        val store = SettingsBackupStore(InMemoryKeyValueStore())
        store.saveIfAbsent(s, null, 5)
        val e = store.get(s)!!
        assertFalse(e.existed)
        assertNull(e.originalValue)
    }

    @Test fun emptyString_isDifferentFromNull() {
        val store = SettingsBackupStore(InMemoryKeyValueStore())
        store.saveIfAbsent(s, "", 5)
        val e = store.get(s)!!
        assertTrue(e.existed)
        assertEquals("", e.originalValue)
    }

    @Test fun incompleteBackup_isIgnored() {
        val kv = InMemoryKeyValueStore()
        kv.putString("backup.${s.key}.value", "x") // existed-marker missing: crash mid-write
        assertNull(SettingsBackupStore(kv).get(s))
    }
}
