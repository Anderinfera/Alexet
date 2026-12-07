package dev.ander.alexet.widget

import android.Manifest
import android.appwidget.AppWidgetManager
import android.content.ContentUris
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.provider.MediaStore
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import dev.ander.alexet.MainActivity
import dev.ander.alexet.R
import dev.ander.alexet.data.AppGraph
import dev.ander.alexet.data.NomediaScanner
import dev.ander.alexet.data.StorageAccess
import dev.ander.alexet.ui.components.animateDpAsState
import dev.ander.alexet.ui.gallery.SettingsSegmentedRow
import dev.ander.alexet.ui.theme.AlexetDesignTokens
import dev.ander.alexet.ui.theme.AlexetTheme
import dev.ander.alexet.ui.theme.tabular
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The slideshow widget's settings: opened when the widget is added (and from its settings later).
 * Photos are chosen in any number of folders, then the time between them.
 */
class SlideshowWidgetConfigActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val widgetId = intent?.getIntExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, AppWidgetManager.INVALID_APPWIDGET_ID)
            ?: AppWidgetManager.INVALID_APPWIDGET_ID
        // Left without "Done" while adding it: the widget is not added.
        setResult(RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
        // Only this app's own slideshow widgets (the screen can be opened by other apps too).
        val provider = AppWidgetManager.getInstance(this).getAppWidgetInfo(widgetId)?.provider
        if (widgetId == AppWidgetManager.INVALID_APPWIDGET_ID ||
            provider != android.content.ComponentName(this, SlideshowWidget::class.java)
        ) {
            finish()
            return
        }
        enableEdgeToEdge()
        val chosen = SlideshowWidgetStore.photos(this, widgetId).map(Uri::toString)
        val interval = SlideshowWidgetStore.interval(this, widgetId)
        setContent {
            AlexetTheme {
                SlideshowPicker(
                    initialPhotos = chosen,
                    initialInterval = interval,
                    onCancel = ::finish,
                    onDone = { photos, seconds ->
                        SlideshowWidgetStore.save(this, widgetId, photos.map(Uri::parse), seconds)
                        SlideshowWidget.update(this, AppWidgetManager.getInstance(this), widgetId)
                        setResult(RESULT_OK, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, widgetId))
                        finish()
                    },
                    onOpenApp = {
                        startActivity(Intent(this, MainActivity::class.java).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                    },
                )
            }
        }
    }
}

/** A folder with its photos, newest first ([newestMs]: the newest one's date). */
private class PickerFolder(val id: Long, val name: String, val photos: List<Uri>, val newestMs: Long)

private val FolderCardScrim = Brush.verticalGradient(
    colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.76f)),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun SlideshowPicker(
    initialPhotos: List<String>,
    initialInterval: Int,
    onCancel: () -> Unit,
    onDone: (List<String>, Int) -> Unit,
    onOpenApp: () -> Unit,
) {
    val context = LocalContext.current
    val colors = MaterialTheme.colorScheme
    var hasAccess by remember { mutableStateOf(hasPhotoAccess(context)) }
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                hasAccess = hasPhotoAccess(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    var folders by remember { mutableStateOf<List<PickerFolder>?>(null) }
    LaunchedEffect(hasAccess) {
        if (hasAccess) {
            folders = null
            folders = withContext(Dispatchers.IO) { loadFolders(context) }
        } else {
            folders = emptyList()
        }
    }
    // In the order they were chosen: the widget shows them in that order.
    val selected = rememberSaveable(
        saver = listSaver(
            save = { it.toList() },
            restore = { mutableStateListOf<String>().apply { addAll(it) } },
        ),
    ) {
        mutableStateListOf<String>().apply { addAll(initialPhotos) }
    }
    val selectedIndexMap by remember {
        derivedStateOf {
            val map = HashMap<String, Int>(selected.size)
            selected.forEachIndexed { idx, uri -> map[uri] = idx + 1 }
            map
        }
    }
    var interval by rememberSaveable { mutableStateOf(initialInterval) }
    var openFolderId by rememberSaveable { mutableStateOf<Long?>(null) }
    val openFolder = folders?.firstOrNull { it.id == openFolderId }
    val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

    BackHandler(enabled = openFolder != null) { openFolderId = null }

    Scaffold(
        modifier = Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            TopAppBar(
                scrollBehavior = scrollBehavior,
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = colors.surface,
                    scrolledContainerColor = colors.surfaceContainer,
                ),
                title = {
                    Text(
                        text = openFolder?.name ?: stringResource(R.string.slideshow_widget_title),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                navigationIcon = {
                    FilledTonalIconButton(
                        onClick = { if (openFolder != null) openFolderId = null else onCancel() },
                        colors = IconButtonDefaults.filledTonalIconButtonColors(
                            containerColor = colors.surfaceContainerHigh,
                            contentColor = colors.onSurface,
                        ),
                        modifier = Modifier
                            .padding(start = 8.dp, end = 4.dp)
                            .size(40.dp),
                    ) {
                        Icon(
                            imageVector = if (openFolder != null) Icons.AutoMirrored.Rounded.ArrowBack else Icons.Rounded.Close,
                            contentDescription = stringResource(if (openFolder != null) R.string.navigate_up else R.string.cancel),
                            modifier = Modifier.size(20.dp),
                        )
                    }
                },
                actions = {
                    if (openFolder != null) {
                        val keys = openFolder.photos.map(Uri::toString)
                        val all = keys.isNotEmpty() && keys.all { it in selectedIndexMap }
                        FilledTonalButton(
                            onClick = {
                                if (all) {
                                    val drop = keys.toHashSet()
                                    selected.removeAll { it in drop }
                                } else {
                                    keys.filterNot { it in selectedIndexMap }.forEach(selected::add)
                                }
                            },
                            shape = CircleShape,
                            contentPadding = PaddingValues(horizontal = 14.dp),
                            colors = ButtonDefaults.filledTonalButtonColors(
                                containerColor = if (all) colors.secondaryContainer else colors.surfaceContainerHigh,
                                contentColor = if (all) colors.onSecondaryContainer else colors.onSurface,
                            ),
                            modifier = Modifier
                                .padding(end = 10.dp)
                                .height(36.dp),
                        ) {
                            Text(
                                text = stringResource(if (all) R.string.slideshow_widget_select_none else R.string.slideshow_widget_select_all),
                                style = MaterialTheme.typography.labelMedium,
                                maxLines = 1,
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = colors.surfaceContainer) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    HorizontalDivider(
                        thickness = 1.dp,
                        color = colors.outlineVariant.copy(alpha = 0.25f),
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = stringResource(R.string.slideshow_widget_interval),
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.primary,
                        )
                        SettingsSegmentedRow(
                            options = SlideshowWidget.INTERVALS.map { it to intervalLabel(context, it) },
                            selected = interval,
                            onSelect = { interval = it },
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.slideshow_widget_chosen, selected.size),
                                style = MaterialTheme.typography.titleSmall.tabular(),
                                color = colors.onSurface,
                                modifier = Modifier.weight(1f),
                            )
                            Button(
                                onClick = { onDone(selected.toList(), interval) },
                                enabled = selected.isNotEmpty(),
                                shape = CircleShape,
                                contentPadding = PaddingValues(horizontal = 24.dp, vertical = 10.dp),
                            ) {
                                Text(
                                    text = stringResource(R.string.slideshow_widget_done),
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        val list = folders
        when {
            list == null -> Box(
                Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentAlignment = Alignment.Center,
            ) {
                CircularProgressIndicator()
            }
            !hasAccess || list.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(32.dp),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Text(
                    text = stringResource(if (hasAccess) R.string.slideshow_widget_no_photos else R.string.slideshow_widget_no_access),
                    style = MaterialTheme.typography.bodyLarge,
                    color = colors.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (!hasAccess) {
                    Spacer(Modifier.size(16.dp))
                    Button(
                        onClick = onOpenApp,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 24.dp, vertical = 12.dp),
                    ) {
                        Text(stringResource(R.string.slideshow_widget_open_app))
                    }
                }
            }
            openFolder == null -> LazyVerticalGrid(
                columns = GridCells.Adaptive(140.dp),
                contentPadding = PaddingValues(12.dp) + padding,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(list, key = { it.id }) { folder ->
                    val chosenHere = remember(folder, selectedIndexMap) {
                        folder.photos.count { it.toString() in selectedIndexMap }
                    }
                    FolderTile(folder = folder, chosen = chosenHere, onClick = { openFolderId = folder.id })
                }
            }
            else -> LazyVerticalGrid(
                columns = GridCells.Adaptive(96.dp),
                contentPadding = PaddingValues(AlexetDesignTokens.MediaGridGap) + padding,
                horizontalArrangement = Arrangement.spacedBy(AlexetDesignTokens.MediaGridGap),
                verticalArrangement = Arrangement.spacedBy(AlexetDesignTokens.MediaGridGap),
                modifier = Modifier.fillMaxSize(),
            ) {
                items(openFolder.photos, key = { it.toString() }) { uri ->
                    val key = uri.toString()
                    val selectionNumber = selectedIndexMap[key]
                    PhotoTile(
                        uri = uri,
                        selectionNumber = selectionNumber,
                        onClick = { if (selectionNumber != null) selected.remove(key) else selected.add(key) },
                    )
                }
            }
        }
    }
}

@Composable
private fun FolderTile(folder: PickerFolder, chosen: Int, onClick: () -> Unit) {
    val cardShape = RoundedCornerShape(AlexetDesignTokens.FolderCardCorner)
    val colors = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(cardShape)
            .clickable(onClick = onClick),
    ) {
        Thumbnail(
            uri = folder.photos.first(),
            modifier = Modifier.fillMaxSize(),
        )
        // Smooth bottom gradient scrim
        Box(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(74.dp)
                .background(FolderCardScrim),
        )
        // Album name & count anchored cleanly over the scrim
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(1.dp),
        ) {
            Text(
                text = folder.name,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = folder.photos.size.toString(),
                style = MaterialTheme.typography.labelSmall.tabular(),
                color = Color.White.copy(alpha = 0.82f),
                maxLines = 1,
            )
        }
        // Circular selection-count badge
        if (chosen > 0) {
            Surface(
                shape = CircleShape,
                color = colors.primary,
                contentColor = colors.onPrimary,
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp),
            ) {
                Text(
                    text = chosen.toString(),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                )
            }
        }
    }
}

@Composable
private fun PhotoTile(uri: Uri, selectionNumber: Int?, onClick: () -> Unit) {
    val chosen = selectionNumber != null
    val colors = MaterialTheme.colorScheme
    val inset by animateDpAsState(
        targetValue = if (chosen) 9.dp else 0.dp,
        label = "WidgetPhotoInset",
    )
    val corner by animateDpAsState(
        targetValue = if (chosen) 12.dp else AlexetDesignTokens.MediaTileCorner,
        label = "WidgetPhotoCorner",
    )
    Box(
        modifier = Modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(AlexetDesignTokens.MediaTileCorner))
            .background(if (chosen) colors.primaryContainer.copy(alpha = 0.45f) else colors.surfaceContainerHighest)
            .clickable(onClick = onClick),
    ) {
        Thumbnail(
            uri = uri,
            modifier = Modifier
                .fillMaxSize()
                .padding(inset)
                .clip(RoundedCornerShape(corner)),
        )
        if (selectionNumber != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(5.dp)
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(colors.primary)
                    .border(1.5.dp, colors.surface, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = selectionNumber.toString(),
                    style = MaterialTheme.typography.labelSmall.tabular(),
                    fontWeight = FontWeight.Bold,
                    color = colors.onPrimary,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun Thumbnail(uri: Uri, modifier: Modifier) {
    val context = LocalContext.current
    AsyncImage(
        model = remember(uri) { ImageRequest.Builder(context).data(uri).size(256).build() },
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = modifier.background(MaterialTheme.colorScheme.surfaceContainerHighest),
    )
}

@Composable
private operator fun PaddingValues.plus(other: PaddingValues): PaddingValues {
    val dir = LocalLayoutDirection.current
    return PaddingValues(
        start = calculateStartPadding(dir) + other.calculateStartPadding(dir),
        top = calculateTopPadding() + other.calculateTopPadding(),
        end = calculateEndPadding(dir) + other.calculateEndPadding(dir),
        bottom = calculateBottomPadding() + other.calculateBottomPadding(),
    )
}

private fun intervalLabel(context: Context, seconds: Int): String = when {
    seconds < 60 -> context.getString(R.string.slideshow_widget_seconds, seconds)
    seconds < 3600 -> context.getString(R.string.slideshow_widget_minutes, seconds / 60)
    else -> context.getString(R.string.slideshow_widget_hours, seconds / 3600)
}

/** The app may read the photos (granted in Alexet itself). */
private fun hasPhotoAccess(context: Context): Boolean {
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && Environment.isExternalStorageManager()) return true
    val permission = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        Manifest.permission.READ_MEDIA_IMAGES
    } else {
        Manifest.permission.READ_EXTERNAL_STORAGE
    }
    if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) return true
    return Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
        ContextCompat.checkSelfPermission(context, Manifest.permission.READ_MEDIA_VISUAL_USER_SELECTED) == PackageManager.PERMISSION_GRANTED
}

/**
 * Photo folders, the one with the newest photo first. Hidden folders (.nomedia ones Alexet knows,
 * and the ones hidden in Alexet) only with "Show hidden"; private folders never.
 */
private fun loadFolders(context: Context): List<PickerFolder> {
    val settings = runCatching { AppGraph.settings(context).settings.value }.getOrNull()
    val showHidden = settings?.showHidden == true
    val hiddenInApp = settings?.hiddenAlbumIds.orEmpty()
    val hiddenMedia = settings?.hiddenMediaIds.orEmpty()
    val folders = ArrayList<PickerFolder>()
    folders += systemFolders(
        context,
        skipBucket = { !showHidden && it in hiddenInApp },
        skipMedia = { !showHidden && it in hiddenMedia },
    )
    if (showHidden && StorageAccess.canReadAllFiles()) {
        folders += hiddenFolders(context, settings.nomediaFolderPaths)
    }
    return folders.sortedByDescending { it.newestMs }
}

/** The folders the system lists, without those [skipBucket] or [skipMedia] names. */
private fun systemFolders(
    context: Context,
    skipBucket: (Long) -> Boolean,
    skipMedia: (Long) -> Boolean,
): List<PickerFolder> {
    // Name, newest date, photos: the query gives the newest first.
    val byFolder = LinkedHashMap<Long, Triple<String, Long, MutableList<Uri>>>()
    val projection = arrayOf(
        MediaStore.Images.Media._ID,
        MediaStore.Images.Media.BUCKET_ID,
        MediaStore.Images.Media.BUCKET_DISPLAY_NAME,
        MediaStore.Images.Media.DATE_MODIFIED,
    )
    runCatching {
        context.contentResolver.query(
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
            projection,
            null,
            null,
            "${MediaStore.Images.Media.DATE_MODIFIED} DESC",
        )?.use { cursor ->
            val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
            val bucketCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_ID)
            val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)
            val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_MODIFIED)
            while (cursor.moveToNext()) {
                val bucket = cursor.getLong(bucketCol)
                if (skipBucket(bucket)) continue
                val id = cursor.getLong(idCol)
                if (skipMedia(id)) continue
                val entry = byFolder.getOrPut(bucket) {
                    Triple(cursor.getString(nameCol) ?: "", cursor.getLong(dateCol) * 1000L, mutableListOf())
                }
                entry.third += ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
            }
        }
    }.onFailure { SlideshowWidget.log("photos not listed", it) }
    return byFolder.map { (id, entry) -> PickerFolder(id, entry.first, entry.third, entry.second) }
}

/** The photos of the hidden (.nomedia) folders Alexet has found (the system does not list them). */
private fun hiddenFolders(context: Context, knownPaths: List<String>): List<PickerFolder> = runCatching {
    NomediaScanner(context).scanKnown(knownPaths).media
        .filter { m ->
            !m.isVideo && !m.isOtherFile && !m.isEncrypted &&
                (m.mimeType.startsWith("image/", ignoreCase = true) ||
                    NomediaScanner.mimeOf(m.displayName)?.startsWith("image/") == true)
        }
        .groupBy { it.bucketId }
        .map { (id, photos) ->
            val newest = photos.sortedByDescending { it.dateModifiedMs }
            PickerFolder(id, newest.first().bucketName, newest.map { it.uri }, newest.first().dateModifiedMs)
        }
}.onFailure { SlideshowWidget.log("hidden photos not listed", it) }.getOrDefault(emptyList())
