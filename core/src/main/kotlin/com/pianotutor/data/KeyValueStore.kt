package com.pianotutor.data

/**
 * Small typed key-value storage behind [ProgressStore] and [SettingsStore].
 * Android backs it with SharedPreferences (same files, keys and value types as before the split);
 * the desktop app backs it with a text file.
 */
interface KeyValueStore {
    fun getString(key: String, default: String?): String?
    fun getInt(key: String, default: Int): Int
    fun getLong(key: String, default: Long): Long
    fun getBoolean(key: String, default: Boolean): Boolean
    /** Keys of every stored entry. */
    fun keys(): Set<String>
    /** Applies all changes made in [block] together. */
    fun edit(block: Editor.() -> Unit)

    interface Editor {
        fun putString(key: String, value: String)
        fun putInt(key: String, value: Int)
        fun putLong(key: String, value: Long)
        fun putBoolean(key: String, value: Boolean)
        fun clear()
    }
}

/** In-memory store; also the base of the file-backed desktop store. Values are kept as strings. */
open class MemoryKeyValueStore(initial: Map<String, String> = emptyMap()) : KeyValueStore {
    private val values = LinkedHashMap(initial)

    @Synchronized override fun getString(key: String, default: String?): String? = values[key] ?: default
    @Synchronized override fun getInt(key: String, default: Int): Int = values[key]?.toIntOrNull() ?: default
    @Synchronized override fun getLong(key: String, default: Long): Long = values[key]?.toLongOrNull() ?: default
    @Synchronized override fun getBoolean(key: String, default: Boolean): Boolean = values[key]?.toBooleanStrictOrNull() ?: default
    @Synchronized override fun keys(): Set<String> = values.keys.toSet()

    @Synchronized override fun edit(block: KeyValueStore.Editor.() -> Unit) {
        object : KeyValueStore.Editor {
            override fun putString(key: String, value: String) { values[key] = value }
            override fun putInt(key: String, value: Int) { values[key] = value.toString() }
            override fun putLong(key: String, value: Long) { values[key] = value.toString() }
            override fun putBoolean(key: String, value: Boolean) { values[key] = value.toString() }
            override fun clear() { values.clear() }
        }.block()
        persist(LinkedHashMap(values))
    }

    /** Called after every [edit] with a copy of all entries. */
    protected open fun persist(snapshot: Map<String, String>) {}
}
