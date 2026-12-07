package dev.ander.alexet

import android.content.Intent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IncomingIntentGuardTest {

    @Test
    fun savedStateOrLaunchedFromHistoryIsAlwaysReplayed() {
        assertTrue(
            IncomingIntentGuard.isReplayedOnCreate(
                hasSavedInstanceState = true,
                intentFlags = 0,
                taskId = 10,
                action = Intent.ACTION_VIEW,
                dataUri = "content://media/external/images/media/42",
                caller = "com.example.files",
                handledKeys = emptyList(),
            ),
        )
        assertTrue(
            IncomingIntentGuard.isReplayedOnCreate(
                hasSavedInstanceState = false,
                intentFlags = Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY,
                taskId = 10,
                action = Intent.ACTION_VIEW,
                dataUri = "content://media/external/images/media/42",
                caller = "com.example.files",
                handledKeys = emptyList(),
            ),
        )
    }

    @Test
    fun processDeathReplayInSameTaskIsBlockedEvenWithoutCaller() {
        val uri = "content://media/external/images/media/42"
        val key = IncomingIntentGuard.handledKey(
            taskId = 10,
            action = Intent.ACTION_EDIT,
            dataUri = uri,
            caller = "com.android.systemui",
        )!!
        val stored = IncomingIntentGuard.recordKey(emptyList(), key)

        // Revived from launcher with no caller info
        assertTrue(
            IncomingIntentGuard.isReplayedOnCreate(
                hasSavedInstanceState = false,
                intentFlags = 0,
                taskId = 10,
                action = Intent.ACTION_EDIT,
                dataUri = uri,
                caller = null,
                handledKeys = stored,
            ),
        )
        // Revived with persisted original caller
        assertTrue(
            IncomingIntentGuard.isReplayedOnCreate(
                hasSavedInstanceState = false,
                intentFlags = 0,
                taskId = 10,
                action = Intent.ACTION_EDIT,
                dataUri = uri,
                caller = "com.android.systemui",
                handledKeys = stored,
            ),
        )
    }

    @Test
    fun reopeningSameUriAfterCleanFinishInReusedTaskIsNotDropped() {
        val uri = "content://media/external/images/media/42"
        val key = IncomingIntentGuard.handledKey(
            taskId = 10,
            action = Intent.ACTION_VIEW,
            dataUri = uri,
            caller = "com.google.android.documentsui",
        )!!
        val stored = IncomingIntentGuard.recordKey(emptyList(), key)

        // Root activity finished cleanly (user pressed Back) -> task keys forgotten
        val afterFinish = IncomingIntentGuard.forgetTask(stored, taskId = 10)
        assertTrue(afterFinish.isEmpty())

        // User taps the exact same photo again; singleTask reuses taskId 10
        assertFalse(
            IncomingIntentGuard.isReplayedOnCreate(
                hasSavedInstanceState = false,
                intentFlags = Intent.FLAG_ACTIVITY_NEW_TASK,
                taskId = 10,
                action = Intent.ACTION_VIEW,
                dataUri = uri,
                caller = "com.google.android.documentsui",
                handledKeys = afterFinish,
            ),
        )
    }

    @Test
    fun reopeningSameUriFromDifferentCallerInSameTaskIsAllowed() {
        val uri = "content://media/external/images/media/42"
        val key = IncomingIntentGuard.handledKey(
            taskId = 10,
            action = Intent.ACTION_VIEW,
            dataUri = uri,
            caller = "com.google.android.documentsui",
        )!!
        val stored = IncomingIntentGuard.recordKey(emptyList(), key)

        // Opened later from SlideshowWidget (different caller) with no history flag
        assertFalse(
            IncomingIntentGuard.isReplayedOnCreate(
                hasSavedInstanceState = false,
                intentFlags = Intent.FLAG_ACTIVITY_NEW_TASK,
                taskId = 10,
                action = Intent.ACTION_VIEW,
                dataUri = uri,
                caller = "dev.ander.alexet",
                handledKeys = stored,
            ),
        )
    }

    @Test
    fun forgetTaskOnlyClearsMatchingTaskAndRecordKeyCapsSize() {
        val initial = listOf("10|ACTION_VIEW|u1|a", "11|ACTION_VIEW|u2|a", "100|ACTION_VIEW|u3|a")
        val afterForget10 = IncomingIntentGuard.forgetTask(initial, taskId = 10)
        assertEquals(listOf("11|ACTION_VIEW|u2|a", "100|ACTION_VIEW|u3|a"), afterForget10)

        val capped = IncomingIntentGuard.recordKey(listOf("k1", "k2", "k3"), "k4", maxEntries = 3)
        assertEquals(listOf("k2", "k3", "k4"), capped)
    }
}
