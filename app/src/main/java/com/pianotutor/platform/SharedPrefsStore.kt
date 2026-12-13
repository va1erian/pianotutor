package com.pianotutor.platform

import android.content.Context
import com.pianotutor.data.KeyValueStore

/** [KeyValueStore] over a SharedPreferences file, keeping the native value types. */
class SharedPrefsStore(context: Context, file: String) : KeyValueStore {
    private val sp = context.applicationContext.getSharedPreferences(file, Context.MODE_PRIVATE)

    // A value stored with another type counts as missing, like a corrupt entry.
    override fun getString(key: String, default: String?): String? = runCatching { sp.getString(key, default) }.getOrDefault(default)
    override fun getInt(key: String, default: Int): Int = runCatching { sp.getInt(key, default) }.getOrDefault(default)
    override fun getLong(key: String, default: Long): Long = runCatching { sp.getLong(key, default) }.getOrDefault(default)
    override fun getBoolean(key: String, default: Boolean): Boolean = runCatching { sp.getBoolean(key, default) }.getOrDefault(default)
    override fun keys(): Set<String> = sp.all.keys.toSet()

    override fun edit(block: KeyValueStore.Editor.() -> Unit) {
        val e = sp.edit()
        object : KeyValueStore.Editor {
            override fun putString(key: String, value: String) { e.putString(key, value) }
            override fun putInt(key: String, value: Int) { e.putInt(key, value) }
            override fun putLong(key: String, value: Long) { e.putLong(key, value) }
            override fun putBoolean(key: String, value: Boolean) { e.putBoolean(key, value) }
            override fun clear() { e.clear() }
        }.block()
        e.apply()
    }
}
