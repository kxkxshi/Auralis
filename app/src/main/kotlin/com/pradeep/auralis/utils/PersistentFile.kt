package com.pradeep.auralis.utils

import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.io.ObjectInputStream
import java.io.ObjectOutputStream
import java.io.Serializable

/** Keeps one object in a [file], such as the queue. The old one stays until the new one is safely on the disk. */
internal class PersistentFile(private val file: File) {
    /** Returns null when nothing has been written yet. */
    fun read(): Any? =
        if (file.isFile) ObjectInputStream(file.inputStream().buffered()).use { it.readObject() } else null

    fun write(payload: Serializable) {
        val newFile = File(file.path + ".tmp")
        try {
            FileOutputStream(newFile).use { stream ->
                val output = ObjectOutputStream(stream)
                output.writeObject(payload)
                output.flush()
                // Only works while the file is open. Closing the output would close it too.
                stream.fd.sync()
            }
            // Replaces the old file in one step, so a kill here can't lose both.
            if (!newFile.renameTo(file)) throw IOException("Could not replace ${file.name}")
        } finally {
            newFile.delete()
        }
    }
}
