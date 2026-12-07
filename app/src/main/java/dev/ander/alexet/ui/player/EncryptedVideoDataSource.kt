package dev.ander.alexet.ui.player

import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.BaseDataSource
import androidx.media3.datasource.DataSpec
import dev.ander.alexet.data.EncryptedFormat
import dev.ander.alexet.data.SecureFolderManager
import java.io.File
import java.io.IOException
import java.util.concurrent.atomic.AtomicReference
import javax.crypto.SecretKey

/**
 * Plays a private-folder video straight from its `.enc` file: each read decrypts only the 1 MB
 * chunk it needs, so a large video no longer has to fit in memory (and seeking stays cheap).
 */
@OptIn(UnstableApi::class)
class EncryptedVideoDataSource(
    private val file: File,
    private val key: SecretKey,
    private val isStillUnlocked: () -> Boolean = defaultUnlockCheck(file, key),
) : BaseDataSource(/* isNetwork = */ false) {
    private var reader: EncryptedFormat.RandomAccessReader? = null
    private var uri: Uri? = null
    private var position = 0L
    private var remaining = 0L
    private var opened = false

    override fun open(dataSpec: DataSpec): Long {
        if (!isStillUnlocked()) {
            throw IOException("Private folder is locked")
        }
        uri = dataSpec.uri
        transferInitializing(dataSpec)
        val r = EncryptedFormat.openRandomAccess(file, key, cachedChunks = 3)
            ?: throw IOException("Not a chunked encrypted file")
        // Checked before the reader is kept: a failed open closes it here, and close() then has no
        // "transfer ended" without a "transfer started".
        if (dataSpec.position > r.size) {
            r.close()
            throw androidx.media3.datasource.DataSourceException(
                androidx.media3.common.PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE,
            )
        }
        reader = r
        position = dataSpec.position
        val available = r.size - position
        remaining = if (dataSpec.length != C.LENGTH_UNSET.toLong()) {
            minOf(dataSpec.length, available).coerceAtLeast(0L)
        } else {
            available
        }
        opened = true
        transferStarted(dataSpec)
        return remaining
    }

    override fun read(buffer: ByteArray, offset: Int, length: Int): Int {
        if (!isStillUnlocked()) {
            val r = reader
            reader = null
            remaining = 0L
            runCatching { r?.close() }
            throw IOException("Private folder is locked")
        }
        if (length == 0) return 0
        if (remaining == 0L) return C.RESULT_END_OF_INPUT
        val r = reader ?: return C.RESULT_END_OF_INPUT
        val n = r.read(position, buffer, offset, minOf(length.toLong(), remaining).toInt())
        if (n < 0) return C.RESULT_END_OF_INPUT
        position += n
        remaining -= n
        bytesTransferred(n)
        return n
    }

    override fun getUri(): Uri? = uri

    override fun close() {
        val r = reader
        reader = null
        uri = null
        remaining = 0L
        val wasOpened = opened
        opened = false
        try {
            r?.close()
        } finally {
            if (wasOpened) {
                transferEnded()
            }
        }
    }

    companion object {
        /** True when [file] can be streamed this way (version 2 format). */
        @Suppress("UNUSED_PARAMETER")
        fun canStream(file: File, key: SecretKey): Boolean =
            runCatching { EncryptedFormat.isChunked(file) }.getOrDefault(false)

        private fun isFileInUnlockedSet(file: File, unlockedPaths: Set<String>): Boolean {
            if (unlockedPaths.isEmpty()) return false
            val parent = file.parentFile
            if (parent != null) {
                val pCan = runCatching { parent.canonicalPath }.getOrDefault(parent.absolutePath).trimEnd('/', '\\')
                val pAbs = parent.absolutePath.trimEnd('/', '\\')
                if (unlockedPaths.any {
                        val d = it.trimEnd('/', '\\')
                        d.equals(pCan, ignoreCase = true) || d.equals(pAbs, ignoreCase = true)
                    }
                ) {
                    return true
                }
            }
            val fAbs = file.absolutePath.replace('\\', '/')
            val fCan = runCatching { file.canonicalPath }.getOrDefault(file.absolutePath).replace('\\', '/')
            return unlockedPaths.any { dir ->
                val prefix = dir.replace('\\', '/').trimEnd('/') + "/"
                fAbs.startsWith(prefix, ignoreCase = true) || fCan.startsWith(prefix, ignoreCase = true)
            }
        }

        private fun defaultUnlockCheck(file: File, key: SecretKey): () -> Boolean {
            val lastUnlockedSet = AtomicReference<Set<String>?>(null)
            return {
                val currentSet = SecureFolderManager.unlockedFolderPaths.value
                when {
                    currentSet.isEmpty() -> {
                        lastUnlockedSet.set(null)
                        false
                    }
                    currentSet === lastUnlockedSet.get() -> true
                    else -> {
                        val active = isFileInUnlockedSet(file, currentSet) &&
                            SecureFolderManager.getActiveKeyForFile(file) == key
                        lastUnlockedSet.set(if (active) currentSet else null)
                        active
                    }
                }
            }
        }
    }
}
