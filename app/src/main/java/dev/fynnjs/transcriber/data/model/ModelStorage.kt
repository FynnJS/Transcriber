package dev.fynnjs.transcriber.data.model

import android.content.Context
import android.os.StatFs
import dev.fynnjs.transcriber.domain.model.SpeechModel
import java.io.File
import java.security.MessageDigest

/** Filesystem layout for speech models: filesDir/models/ggml-*.bin. */
class ModelStorage(context: Context) {
    val directory: File = File(context.filesDir, "models")

    fun file(model: SpeechModel): File = File(directory, model.fileName)

    fun partFile(model: SpeechModel): File = File(directory, "${model.fileName}.part")

    fun isPresent(model: SpeechModel): Boolean {
        val file = file(model)
        return file.isFile && file.length() == model.approxBytes
    }

    fun delete(model: SpeechModel) {
        file(model).delete()
        partFile(model).delete()
    }

    /**
     * Creates the folder if needed. `mkdirs()` fails when another download created the folder
     * in the meantime, so the result is checked on disk instead of trusting its return value.
     */
    fun directoryReady(): Boolean = directory.isDirectory || directory.mkdirs() || directory.isDirectory

    /** True when the volume still has room for the bytes of [model] that are not downloaded yet. */
    fun hasRoomFor(model: SpeechModel): Boolean {
        val missingBytes = (model.approxBytes - partFile(model).length()).coerceAtLeast(0L)
        return availableBytes() >= missingBytes
    }

    /** Free bytes on the volume that stores the models. */
    fun availableBytes(): Long = runCatching {
        StatFs(directory.path).availableBytes
    }.getOrDefault(Long.MAX_VALUE)

    fun sha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().buffered().use { input ->
            val buffer = ByteArray(128 * 1024)
            while (true) {
                val read = input.read(buffer)
                if (read < 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
