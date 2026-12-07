package dev.ander.alexet.integration

import android.app.Activity
import android.app.Application
import android.content.Context
import android.content.ContextWrapper
import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class ExternalPlayerTest {

    @Test
    fun launchFlags_forActivity_omitsNewTaskFlag() {
        val activity = object : Activity() {}
        val flags = ExternalPlayer.launchFlags(activity)

        assertEquals(0, flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        assertNotEquals(0, flags and Intent.FLAG_ACTIVITY_SINGLE_TOP)
        assertNotEquals(0, flags and Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    @Test
    fun launchFlags_forWrappedActivity_omitsNewTaskFlag() {
        val activity = object : Activity() {}
        val wrapped = object : ContextWrapper(null) {
            override fun getBaseContext(): Context = activity
        }
        val flags = ExternalPlayer.launchFlags(wrapped)

        assertEquals(0, flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        assertNotEquals(0, flags and Intent.FLAG_ACTIVITY_SINGLE_TOP)
        assertNotEquals(0, flags and Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }

    @Test
    fun launchFlags_forApplicationContext_addsNewTaskFlag() {
        val app = Application()
        val flags = ExternalPlayer.launchFlags(app)

        assertNotEquals(0, flags and Intent.FLAG_ACTIVITY_NEW_TASK)
        assertNotEquals(0, flags and Intent.FLAG_ACTIVITY_SINGLE_TOP)
        assertNotEquals(0, flags and Intent.FLAG_ACTIVITY_CLEAR_TOP)
    }
}
