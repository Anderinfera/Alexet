package dev.ander.alexet.data

import org.json.JSONObject

/** Where a background picture is shown: behind the folders, or behind files (an open folder, file search). */
enum class BackgroundTarget { FOLDERS, CONTENT }

/** A picture shown instead of the plain background color, blurred and/or darkened. */
@androidx.compose.runtime.Immutable
data class PaneBackground(
    /** Copy of the chosen picture in the app's files; null: the plain color. */
    val imagePath: String? = null,
    /** Bumped on each new picture: the copy keeps its name, so it is loaded again. */
    val imageVersion: Long = 0L,
    /** Blur, 0 (sharp) to [MAX_BLUR] percent. */
    val blur: Int = 0,
    /** Darkening, 0 to [MAX_DIM] percent. */
    val dim: Int = 0,
) {
    val isSet: Boolean get() = imagePath != null

    fun toJson(): JSONObject = JSONObject().apply {
        imagePath?.let { put("imagePath", it) }
        put("imageVersion", imageVersion)
        put("blur", blur)
        put("dim", dim)
    }

    companion object {
        const val MAX_BLUR = 100
        const val MAX_DIM = 90

        fun parse(o: JSONObject?): PaneBackground {
            if (o == null) return PaneBackground()
            return PaneBackground(
                imagePath = o.optString("imagePath").takeIf { it.isNotBlank() },
                imageVersion = o.optLong("imageVersion", 0L),
                blur = o.optInt("blur", 0).coerceIn(0, MAX_BLUR),
                dim = o.optInt("dim", 0).coerceIn(0, MAX_DIM),
            )
        }
    }
}

/** The two backgrounds. Device-local: the pictures are files of this phone, so they are not exported. */
@androidx.compose.runtime.Immutable
data class AppBackgroundConfig(
    val folders: PaneBackground = PaneBackground(),
    val content: PaneBackground = PaneBackground(),
) {
    operator fun get(target: BackgroundTarget): PaneBackground = when (target) {
        BackgroundTarget.FOLDERS -> folders
        BackgroundTarget.CONTENT -> content
    }

    fun with(target: BackgroundTarget, value: PaneBackground): AppBackgroundConfig = when (target) {
        BackgroundTarget.FOLDERS -> copy(folders = value)
        BackgroundTarget.CONTENT -> copy(content = value)
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("folders", folders.toJson())
        put("content", content.toJson())
    }

    companion object {
        fun parse(o: JSONObject?): AppBackgroundConfig {
            if (o == null) return AppBackgroundConfig()
            return AppBackgroundConfig(
                folders = PaneBackground.parse(o.optJSONObject("folders")),
                content = PaneBackground.parse(o.optJSONObject("content")),
            )
        }
    }
}
