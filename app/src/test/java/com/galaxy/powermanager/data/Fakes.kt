package com.galaxy.powermanager.data

class InMemoryKeyValueStore : KeyValueStore {
    val map = mutableMapOf<String, String?>()
    override fun getString(key: String) = map[key]
    override fun putString(key: String, value: String?) { map[key] = value }
    override fun remove(key: String) { map.remove(key) }
    override fun contains(key: String) = map.containsKey(key)
}

/** Simulates Settings.Global, including permission and a system that overrides values. */
class FakeSettingsAccess(
    var permission: Boolean = true,
    initial: Map<String, String> = emptyMap(),
) : SettingsAccess {
    val values = initial.toMutableMap()
    var writes = 0
    var throwSecurityOnWrite = false
    /** If set, every write of this key is replaced by the given value (system override). */
    val overrides = mutableMapOf<String, String>()

    override fun hasWritePermission() = permission
    override fun read(key: String): String? = values[key]
    override fun write(key: String, value: String) {
        if (!permission || throwSecurityOnWrite) throw SecurityException("Permission denial")
        writes++
        values[key] = overrides[key] ?: value
    }
    override fun delete(key: String): String {
        if (!permission) throw SecurityException("Permission denial")
        values.remove(key)
        return "fake-delete"
    }
}
