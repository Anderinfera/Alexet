package dev.ander.alexet.data

import android.content.Context
import android.content.ContextWrapper
import android.content.SharedPreferences
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FolderDiskStateTest {

    private val saved = HashMap<String, String>()
    private val state = FolderDiskState(object : FolderDiskState.Store {
        override fun get(key: String) = saved[key]
        override fun put(key: String, value: String) {
            saved[key] = value
        }
    })

    private val camera = "/storage/emulated/0/DCIM/Camera"
    private val now = 1_800_000_000_000L

    /** A folder date (ns) [agoMs] before [now]. */
    private fun dated(agoMs: Long) = (now - agoMs) * 1_000_000L

    @Test
    fun aFolderIsListedOnceUntilItsDateMoves() {
        val date = dated(60_000L)
        assertTrue(state.needsListing(camera, date, nowMs = now))
        state.listed(camera, date, nowMs = now)
        assertFalse(state.needsListing(camera, date, nowMs = now + 1_000L))
        // A file came or went.
        assertTrue(state.needsListing(camera, dated(10L), nowMs = now + 1_000L))
    }

    @Test
    fun anOldListingTheGestureAndAClockGoingBackListAgain() {
        val date = dated(60_000L)
        state.listed(camera, date, nowMs = now)
        assertTrue(state.needsListing(camera, date, nowMs = now + FolderDiskState.FULL_LIST_MS))
        assertTrue(state.needsListing(camera, date, nowMs = now + 1_000L, force = true))
        assertTrue(state.needsListing(camera, date, nowMs = now - 1_000L))
    }

    @Test
    fun aListingRightAfterAChangeIsNotTrusted() {
        // The folder changed half a second before it was listed: a change in that moment (or a
        // card keeping dates to two seconds) may not show in its date.
        val date = dated(500L)
        state.listed(camera, date, nowMs = now)
        assertTrue(state.needsListing(camera, date, nowMs = now + 5_000L))
    }

    @Test
    fun aDamagedEntryListsAgain() {
        saved[camera] = "garbage"
        assertTrue(state.needsListing(camera, dated(60_000L), nowMs = now))
        saved[camera] = "7:"
        assertTrue(state.needsListing(camera, 7L, nowMs = now))
    }

    @Test
    fun sharedPreferencesStoreCommitsOffMainThread() {
        val backing = HashMap<String, String?>()
        var commitCalls = 0
        var applyCalls = 0
        val prefs = object : SharedPreferences {
            override fun getAll(): MutableMap<String, *> = HashMap(backing)
            override fun getString(key: String, defValue: String?): String? = backing[key] ?: defValue
            override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? = defValues
            override fun getInt(key: String, defValue: Int): Int = defValue
            override fun getLong(key: String, defValue: Long): Long = defValue
            override fun getFloat(key: String, defValue: Float): Float = defValue
            override fun getBoolean(key: String, defValue: Boolean): Boolean = defValue
            override fun contains(key: String): Boolean = backing.containsKey(key)
            override fun registerOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
            override fun unregisterOnSharedPreferenceChangeListener(l: SharedPreferences.OnSharedPreferenceChangeListener?) = Unit
            override fun edit(): SharedPreferences.Editor = object : SharedPreferences.Editor {
                private val pending = HashMap<String, String?>()
                override fun putString(key: String, value: String?) = apply { pending[key] = value }
                override fun putStringSet(key: String, values: MutableSet<String>?) = this
                override fun putInt(key: String, value: Int) = this
                override fun putLong(key: String, value: Long) = this
                override fun putFloat(key: String, value: Float) = this
                override fun putBoolean(key: String, value: Boolean) = this
                override fun remove(key: String) = this
                override fun clear() = this
                override fun commit(): Boolean {
                    commitCalls++
                    backing.putAll(pending)
                    return true
                }
                override fun apply() {
                    applyCalls++
                    backing.putAll(pending)
                }
            }
        }
        val ctx = object : ContextWrapper(null) {
            override fun getApplicationContext(): Context = this
            override fun getSharedPreferences(name: String?, mode: Int): SharedPreferences = prefs
        }
        val diskState = FolderDiskState.of(ctx)
        val date = dated(60_000L)
        assertTrue(diskState.needsListing(camera, date, nowMs = now))
        diskState.listed(camera, date, nowMs = now)
        assertEquals(1, commitCalls)
        assertEquals(0, applyCalls)
        assertFalse(diskState.needsListing(camera, date, nowMs = now + 1_000L))
    }
}
