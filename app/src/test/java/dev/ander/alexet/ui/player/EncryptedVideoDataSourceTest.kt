package dev.ander.alexet.ui.player

import android.net.DummyUri
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.DataSourceException
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.TransferListener
import dev.ander.alexet.data.EncryptedFormat
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.Random
import java.util.concurrent.atomic.AtomicBoolean
import javax.crypto.spec.SecretKeySpec
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

@OptIn(UnstableApi::class)
class EncryptedVideoDataSourceTest {

    private val key = SecretKeySpec(ByteArray(32) { (it + 7).toByte() }, "AES")
    private val dummyUri: Uri = DummyUri("file:///private/test.enc")

    private fun writeEncryptedTempFile(plain: ByteArray): File {
        val sealed = ByteArrayOutputStream().also {
            EncryptedFormat.encrypt(ByteArrayInputStream(plain), it, key)
        }.toByteArray()
        return File.createTempFile("enc_video_ds_", ".enc").apply {
            deleteOnExit()
            writeBytes(sealed)
        }
    }

    private fun dataSpec(position: Long = 0L, length: Long = C.LENGTH_UNSET.toLong()): DataSpec =
        DataSpec.Builder()
            .setUri(dummyUri)
            .setPosition(position)
            .setLength(length)
            .build()

    @Test
    fun openClampsLengthToAvailableBytesAndReadsExactRemainder() {
        val plain = ByteArray(1024).also { Random(42).nextBytes(it) }
        val file = writeEncryptedTempFile(plain)
        val ds = EncryptedVideoDataSource(file, key, isStillUnlocked = { true })
        val listener = RecordingTransferListener()
        ds.addTransferListener(listener)

        // Request 500 bytes starting at offset 900 -> only 124 bytes exist before EOF.
        val opened = ds.open(dataSpec(position = 900L, length = 500L))
        assertEquals(124L, opened)
        assertEquals(1, listener.starts)
        assertEquals(0, listener.ends)

        val buf = ByteArray(256)
        val n = ds.read(buf, 0, buf.size)
        assertEquals(124, n)
        assertArrayEquals(plain.copyOfRange(900, 1024), buf.copyOf(n))
        assertEquals(C.RESULT_END_OF_INPUT, ds.read(buf, 0, buf.size))

        ds.close()
        assertEquals(1, listener.ends)
        assertEquals(124, listener.bytes)
    }

    @Test
    fun openRejectsWhenVaultIsLockedWithoutStartingTransfer() {
        val plain = ByteArray(256) { it.toByte() }
        val file = writeEncryptedTempFile(plain)
        val ds = EncryptedVideoDataSource(file, key, isStillUnlocked = { false })
        val listener = RecordingTransferListener()
        ds.addTransferListener(listener)

        try {
            ds.open(dataSpec())
            fail("Expected IOException when private folder is locked")
        } catch (_: IOException) {
            // Expected
        }
        ds.close()
        assertEquals(0, listener.starts)
        assertEquals(0, listener.ends)
    }

    @Test
    fun readRejectsAndClosesReaderImmediatelyWhenVaultLocksMidStream() {
        val plain = ByteArray(4096).also { Random(99).nextBytes(it) }
        val file = writeEncryptedTempFile(plain)
        val unlocked = AtomicBoolean(true)
        val ds = EncryptedVideoDataSource(file, key, isStillUnlocked = { unlocked.get() })
        val listener = RecordingTransferListener()
        ds.addTransferListener(listener)

        assertEquals(plain.size.toLong(), ds.open(dataSpec()))
        val firstChunk = ByteArray(512)
        assertEquals(512, ds.read(firstChunk, 0, firstChunk.size))
        assertArrayEquals(plain.copyOfRange(0, 512), firstChunk)

        // Vault locks while playback is active: next read must fail immediately and close/wipe reader.
        unlocked.set(false)
        try {
            ds.read(firstChunk, 0, firstChunk.size)
            fail("Expected IOException once vault locks mid-stream")
        } catch (_: IOException) {
            // Expected
        }

        // Subsequent close() still balances transferStarted with exactly one transferEnded.
        ds.close()
        assertEquals(1, listener.starts)
        assertEquals(1, listener.ends)
    }

    @Test
    fun openPastEndOfFileThrowsOutOfRangeWithoutTransferEnded() {
        val plain = ByteArray(128) { 1 }
        val file = writeEncryptedTempFile(plain)
        val ds = EncryptedVideoDataSource(file, key, isStillUnlocked = { true })
        val listener = RecordingTransferListener()
        ds.addTransferListener(listener)

        try {
            ds.open(dataSpec(position = 200L))
            fail("Expected DataSourceException for position > size")
        } catch (e: DataSourceException) {
            assertEquals(PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE, e.reason)
        }
        ds.close()
        assertEquals(0, listener.starts)
        assertEquals(0, listener.ends)
    }

    @Test
    fun readsFullMultiChunkStreamCleanly() {
        val plain = ByteArray(EncryptedFormat.CHUNK + 2048).also { Random(7).nextBytes(it) }
        val file = writeEncryptedTempFile(plain)
        val ds = EncryptedVideoDataSource(file, key, isStillUnlocked = { true })

        val total = ds.open(dataSpec())
        assertEquals(plain.size.toLong(), total)

        val out = ByteArrayOutputStream(plain.size)
        val buf = ByteArray(16 * 1024)
        while (true) {
            val n = ds.read(buf, 0, buf.size)
            if (n == C.RESULT_END_OF_INPUT) break
            assertTrue(n > 0)
            out.write(buf, 0, n)
        }
        ds.close()
        assertArrayEquals(plain, out.toByteArray())
    }

    private class RecordingTransferListener : TransferListener {
        var starts = 0
        var ends = 0
        var bytes = 0

        override fun onTransferInitializing(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {}

        override fun onTransferStart(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            starts++
        }

        override fun onBytesTransferred(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean, bytesTransferred: Int) {
            bytes += bytesTransferred
        }

        override fun onTransferEnd(source: DataSource, dataSpec: DataSpec, isNetwork: Boolean) {
            ends++
        }
    }
}
