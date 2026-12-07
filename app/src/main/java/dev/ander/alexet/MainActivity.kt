package dev.ander.alexet

import android.content.Intent
import java.util.concurrent.atomic.AtomicBoolean
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.os.SystemClock
import dev.ander.alexet.data.AppLog as Log
import android.view.WindowManager
import androidx.fragment.app.FragmentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import dev.ander.alexet.data.FrameMonitor
import dev.ander.alexet.ui.gallery.GalleryApp
import dev.ander.alexet.ui.gallery.GalleryViewModel
import dev.ander.alexet.ui.theme.AlexetTheme

private const val STARTUP_TAG = "AlexetStartup"

/** Tolerance around Alexet's visible spans (MediaStore dates have 1 s resolution). */
private const val SPAN_SLACK_MS = 2_000L

private const val HANDLED_PREFS = "incoming_intents"
private const val HANDLED_KEYS = "handled"
private const val HANDLED_LIST = "handled_ordered"
private const val HANDLED_MAX = 32

class MainActivity : FragmentActivity() {

    private val viewModel: GalleryViewModel by viewModels()

    /**
     * Wall-clock spans when the activity was visible (onStart..onStop): the current one and the
     * previous one. The screenshot "Edit" opens a chooser or editor over Alexet first, so Alexet is
     * usually stopped by the time ACTION_EDIT arrives; whether the screenshot was taken inside the
     * app is decided by its capture time instead.
     */
    private var visibleSince = 0L
    private var lastVisibleFrom = 0L
    private var lastVisibleUntil = 0L
    private var frameMonitor: FrameMonitor? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        val createdAt = SystemClock.elapsedRealtime()
        val splashScreen = installSplashScreen()
        super.onCreate(savedInstanceState)
        if (!isTaskRoot
            && intent.hasCategory(Intent.CATEGORY_LAUNCHER)
            && intent.action == Intent.ACTION_MAIN
        ) {
            finish()
            return
        }
        // Hold system splash only until the first Compose frame, then show in-app loader.
        val keepSplash = AtomicBoolean(true)
        splashScreen.setKeepOnScreenCondition { keepSplash.get() }
        setHighRefreshRate()
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.auto(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        // Recreated (rotation, fold, process restore) or reopened from Recents: the edit / view
        // intent that started the task was already handled; replaying it reopened the editor.
        val caller = callerId()
        val replayed = IncomingIntentGuard.isReplayedOnCreate(
            hasSavedInstanceState = savedInstanceState != null,
            intentFlags = intent.flags,
            taskId = taskId,
            action = intent.action,
            dataUri = intent.data?.toString(),
            caller = caller,
            handledKeys = handledKeys(),
        )
        Log.event("Lifecycle") { "onCreate task=$taskId restored=${savedInstanceState != null} intent=${intent.action} ${intent.data} caller=$caller replayed=$replayed" }
        if (!replayed) handleIncoming(intent, rememberForTask = true, caller = caller)
        setContent {
            AlexetTheme {
                GalleryApp(
                    viewModel = viewModel,
                    onFoldersFirstShown = ::foldersFirstShown,
                    onSplashDismiss = {
                        if (keepSplash.getAndSet(false) && BuildConfig.DEBUG) {
                            Log.d(STARTUP_TAG, "splash -> loader after ${SystemClock.elapsedRealtime() - createdAt} ms")
                        }
                    },
                )
            }
        }
        startFrameMonitor()
        // Pre-open Coil's disk cache journal off Main so first cover thumbnails don't wait on it.
        Thread({ runCatching { coil3.SingletonImageLoader.get(applicationContext).diskCache } }, "CoilDiskWarmup").start()
    }

    override fun onDestroy() {
        frameMonitor?.stop()
        if (isFinishing && isTaskRoot) {
            forgetHandledForTask(taskId)
        }
        super.onDestroy()
    }

    /**
     * Runs while the folders are not shown yet for the first time (the one-off check for light
     * mode needs the frames of the loading animation); otherwise only for the log summary.
     */
    private fun foldersFirstShown() {
        val slow = FrameMonitor.isTooSlow(frameMonitor?.recentAverageGapMs())
        frameMonitor?.stop()
        if (!Log.enabled) frameMonitor = null
        viewModel.onFoldersFirstShown(slow)
    }

    private fun startFrameMonitor() {
        Log.event("FrameMonitor") {
            val d = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) display else null
            "device ${Build.MANUFACTURER} ${Build.MODEL} sdk=${Build.VERSION.SDK_INT} " +
                "display=${d?.refreshRate} Hz mode=${d?.mode?.physicalWidth}x${d?.mode?.physicalHeight} " +
                "cpus=${Runtime.getRuntime().availableProcessors()}"
        }
        val firstOpenCheck = viewModel.needsFirstOpenCheck()
        // Nothing reads its frames then (no first-run check, no debug log): no frame callback
        // for every vsync of the first seconds. Checked after the view model, which loads the
        // settings that switch the debug log on.
        if (!firstOpenCheck && !Log.enabled) return
        frameMonitor = FrameMonitor(
            maxRunMs = if (firstOpenCheck) FrameMonitor.FIRST_RUN_MAX_MS else FrameMonitor.LOG_AFTER_MS,
        ).also { it.start() }
    }

    override fun onStart() {
        super.onStart()
        frameMonitor?.start()
        Log.event("Lifecycle") { "onStart task=$taskId" }
        visibleSince = System.currentTimeMillis()
        dev.ander.alexet.data.AppGraph.smartSearchIfCreated()?.setAppVisible(true)
    }

    override fun onStop() {
        super.onStop()
        frameMonitor?.stop()
        Log.event("Lifecycle") { "onStop" }
        dev.ander.alexet.data.AppGraph.smartSearchIfCreated()?.setAppVisible(false)
        // A change from the last moment is otherwise written ~120 ms later; the system may kill a
        // stopped app before that.
        dev.ander.alexet.data.AppGraph.settings(this).flushInBackground()
        dev.ander.alexet.data.FolderUsage.flush(this)
        lastVisibleFrom = visibleSince
        lastVisibleUntil = System.currentTimeMillis()
        visibleSince = 0L
    }

    override fun onPictureInPictureModeChanged(isInPictureInPictureMode: Boolean, newConfig: android.content.res.Configuration) {
        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)
        Log.event("Lifecycle") { "pictureInPicture=$isInPictureInPictureMode" }
        dev.ander.alexet.ui.player.PictureInPicture.onModeChanged(isInPictureInPictureMode)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Log.event("Lifecycle") { "onNewIntent ${intent.action} ${intent.data}" }
        setIntent(intent)
        handleIncoming(intent, rememberForTask = false)
    }

    /** Snapshot of the visible spans, checked once the screenshot's capture time is known. */
    private fun visibleSpans(): (Long) -> Boolean {
        val now = System.currentTimeMillis()
        val spans = buildList {
            if (lastVisibleFrom > 0L) add(lastVisibleFrom - SPAN_SLACK_MS..lastVisibleUntil + SPAN_SLACK_MS)
            if (visibleSince > 0L) add(visibleSince - SPAN_SLACK_MS..now + SPAN_SLACK_MS)
        }
        return { time -> spans.any { time in it } }
    }

    private fun callerId(): String? {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            launchedFromPackage?.takeIf { it.isNotBlank() }?.let { return it }
        }
        return referrer?.host?.takeIf { it.isNotBlank() } ?: referrer?.toString()?.takeIf { it.isNotBlank() }
    }

    /**
     * Oldest first. Kept as one ordered string: a StringSet has no order, so trimming it to the
     * limit dropped random entries, possibly the task's own root intent.
     */
    private fun handledKeys(): List<String> {
        val prefs = getSharedPreferences(HANDLED_PREFS, MODE_PRIVATE)
        prefs.getString(HANDLED_LIST, null)?.let { list -> return list.split('\n').filter { it.isNotEmpty() } }
        return prefs.getStringSet(HANDLED_KEYS, emptySet()).orEmpty().toList() // older versions
    }

    private fun rememberHandled(intent: Intent, caller: String?) {
        val key = IncomingIntentGuard.handledKey(taskId, intent.action, intent.data?.toString(), caller) ?: return
        val updated = IncomingIntentGuard.recordKey(handledKeys(), key, HANDLED_MAX)
        getSharedPreferences(HANDLED_PREFS, MODE_PRIVATE).edit()
            .putString(HANDLED_LIST, updated.joinToString("\n"))
            .remove(HANDLED_KEYS)
            .apply()
    }

    private fun forgetHandledForTask(taskId: Int) {
        val existing = handledKeys()
        val updated = IncomingIntentGuard.forgetTask(existing, taskId)
        if (updated.size == existing.size) return
        getSharedPreferences(HANDLED_PREFS, MODE_PRIVATE).edit()
            .putString(HANDLED_LIST, updated.joinToString("\n"))
            .remove(HANDLED_KEYS)
            .apply()
    }

    private fun handleIncoming(intent: Intent?, rememberForTask: Boolean, caller: String? = null) {
        if (intent == null) return
        Log.event("Intent") { "handle ${intent.action} ${intent.data} flags=0x${Integer.toHexString(intent.flags)} remember=$rememberForTask" }
        // Only task-root intents delivered to onCreate are remembered; onNewIntent deliveries
        // are never replayed by the system as a task's baseIntent.
        if (rememberForTask) rememberHandled(intent, caller)
        when {
            // A finished quick edit's notification: the gallery at the file's folder.
            intent.action == dev.ander.alexet.integration.ExportService.ACTION_SHOW_FOLDER -> {
                val folderId = intent.getLongExtra(dev.ander.alexet.integration.ExportService.EXTRA_FOLDER_ID, Long.MIN_VALUE)
                if (folderId != Long.MIN_VALUE) viewModel.requestShowFolder(folderId)
            }
            intent.action == Intent.ACTION_EDIT -> intent.data?.let {
                viewModel.editUri(it, wasOnScreenAt = visibleSpans())
            }
            intent.action == Intent.ACTION_VIEW || intent.data != null -> intent.data?.let {
                // A photo of a hidden folder tapped on the slideshow widget comes renamed.
                viewModel.openUri(dev.ander.alexet.widget.SlideshowWidget.openedUri(it))
            }
            else -> return
        }
        // Handled once: a later recreate must not open the same file again.
        setIntent(Intent(Intent.ACTION_MAIN).setPackage(packageName))
    }

    private fun setHighRefreshRate() {
        val currentDisplay = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            display
        } else {
            @Suppress("DEPRECATION")
            windowManager.defaultDisplay
        }
        val current = currentDisplay?.mode ?: return
        // Only modes at the current resolution: on phones offering FHD+ and QHD+ the fastest mode
        // could be the other one, and switching to it blanked the screen at start.
        val maxMode = currentDisplay.supportedModes
            .filter { it.physicalWidth == current.physicalWidth && it.physicalHeight == current.physicalHeight }
            .maxByOrNull { it.refreshRate } ?: return
        val params = window.attributes
        params.preferredDisplayModeId = maxMode.modeId
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            params.layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }
        window.attributes = params
    }
}

/**
 * Pure replay-detection logic for [MainActivity] incoming task-root intents (`ACTION_EDIT` / `ACTION_VIEW`).
 *
 * The system keeps the intent that created a task and can recreate the root activity with it after
 * process death (LMK / app update), even from Recents or the launcher icon without saved state.
 * Only `onCreate` task-root intents are recorded, and keys for a task are cleared when the root
 * activity finishes cleanly (`isFinishing && isTaskRoot`), so reopening the same URI from another
 * app or widget in a reused `singleTask` task is not falsely dropped.
 */
internal object IncomingIntentGuard {
    fun baseKey(taskId: Int, action: String?, dataUri: String?): String? {
        if (action != Intent.ACTION_EDIT && action != Intent.ACTION_VIEW && dataUri == null) return null
        return "$taskId|${action.orEmpty()}|${dataUri.orEmpty()}"
    }

    fun handledKey(
        taskId: Int,
        action: String?,
        dataUri: String?,
        caller: String?,
    ): String? {
        val base = baseKey(taskId, action, dataUri) ?: return null
        val cleanCaller = caller?.trim().orEmpty()
        return if (cleanCaller.isEmpty()) base else "$base|$cleanCaller"
    }

    fun isReplayedOnCreate(
        hasSavedInstanceState: Boolean,
        intentFlags: Int,
        taskId: Int,
        action: String?,
        dataUri: String?,
        caller: String?,
        handledKeys: Collection<String>,
    ): Boolean {
        if (hasSavedInstanceState) return true
        if ((intentFlags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY) != 0) return true
        val base = baseKey(taskId, action, dataUri) ?: return false
        val cleanCaller = caller?.trim().orEmpty()
        if (cleanCaller.isEmpty()) {
            return handledKeys.any { it == base || it.startsWith("$base|") }
        }
        return "$base|$cleanCaller" in handledKeys || base in handledKeys
    }

    fun recordKey(existing: List<String>, key: String, maxEntries: Int = HANDLED_MAX): List<String> =
        existing.filter { it != key }.takeLast((maxEntries - 1).coerceAtLeast(0)) + key

    fun forgetTask(existing: List<String>, taskId: Int): List<String> {
        val prefix = "$taskId|"
        return existing.filterNot { it.startsWith(prefix) }
    }
}
