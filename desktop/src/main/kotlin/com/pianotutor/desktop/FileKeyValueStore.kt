package com.pianotutor.desktop

import com.pianotutor.data.MemoryKeyValueStore
import java.io.File
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.Properties

/** Key-value store kept in a `.properties` file; rewritten through a temporary file on every change. */
class FileKeyValueStore(private val file: File) : MemoryKeyValueStore(load(file)) {

    override fun persist(snapshot: Map<String, String>) {
        runCatching {
            file.parentFile?.mkdirs()
            val tmp = File(file.path + ".tmp")
            tmp.outputStream().use { out -> Properties().apply { putAll(snapshot) }.store(out, null) }
            Files.move(tmp.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING)
        }
    }

    private companion object {
        fun load(file: File): Map<String, String> = runCatching {
            if (!file.exists()) return emptyMap()
            val p = Properties()
            file.inputStream().use { p.load(it) }
            p.stringPropertyNames().associateWith { p.getProperty(it) }
        }.getOrDefault(emptyMap())
    }
}
