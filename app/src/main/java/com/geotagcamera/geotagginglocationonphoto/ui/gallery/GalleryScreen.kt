package com.geotagcamera.geotagginglocationonphoto.ui.gallery

import androidx.compose.material.icons.outlined.Map
import androidx.compose.material.icons.outlined.Search
import com.geotagcamera.geotagginglocationonphoto.ui.common.thumbnailRequest
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import com.geotagcamera.geotagginglocationonphoto.i18n.Lang
import com.geotagcamera.geotagginglocationonphoto.i18n.tr
import com.geotagcamera.geotagginglocationonphoto.util.AppErrors
import com.geotagcamera.geotagginglocationonphoto.i18n.trn
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.outlined.AddPhotoAlternate
import kotlinx.coroutines.flow.first
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.DropdownMenu
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.PictureAsPdf
import androidx.compose.material.icons.outlined.FileDownload
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.automirrored.outlined.DriveFileMove
import android.app.Activity
import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import kotlinx.coroutines.flow.distinctUntilChanged
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.SelectAll
import androidx.compose.material.icons.outlined.Share
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.PhotoCamera
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil.compose.AsyncImage
import com.geotagcamera.geotagginglocationonphoto.data.PhotoEntity
import com.geotagcamera.geotagginglocationonphoto.ui.common.AppScaffold
import com.geotagcamera.geotagginglocationonphoto.ui.common.tellNoPicker
import com.geotagcamera.geotagginglocationonphoto.ui.common.tryLaunch
import com.geotagcamera.geotagginglocationonphoto.ui.theme.ProofColors


@OptIn(ExperimentalFoundationApi::class)
@Composable
fun GalleryScreen(
    onOpenPhoto: (Long) -> Unit = {},
    onVerifyExternal: (String) -> Unit = {},
    /** Back to the camera, which is home. */
    onBack: () -> Unit = {},
    onOpenMap: () -> Unit = {},
    viewModel: GalleryViewModel = viewModel()
) {
    val context = LocalContext.current
    val hasPhotos by viewModel.hasPhotos.collectAsStateWithLifecycle()
    val shown by viewModel.shown.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    val dates by viewModel.dates.collectAsStateWithLifecycle()
    val newestFirst by viewModel.newestFirst.collectAsStateWithLifecycle()
    var searchOpen by rememberSaveable { mutableStateOf(search.isNotEmpty()) }
    val projects by viewModel.projects.collectAsStateWithLifecycle()
    val filter by viewModel.filter.collectAsStateWithLifecycle()
    val exportState by viewModel.export.collectAsStateWithLifecycle()
    var menuOpen by rememberSaveable { mutableStateOf(false) }
    var pickFormat by rememberSaveable { mutableStateOf(false) }
    var moveDialog by rememberSaveable { mutableStateOf(false) }
    var manageProjects by rememberSaveable { mutableStateOf(false) }
    val galleryMessage by viewModel.message.collectAsStateWithLifecycle()
    val snackbar = remember { androidx.compose.material3.SnackbarHostState() }
    LaunchedEffect(galleryMessage) { galleryMessage?.let { snackbar.showSnackbar(it); viewModel.messageShown() } }
    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris -> viewModel.importPhotos(uris) }
    // Without it Android hides the GPS in the picked photos. A "no" still imports: the proof carries the location.
    val importAccess = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        // Document picker only: access to photos from any other picker ends with this session.
        if (!importLauncher.tryLaunch(arrayOf("image/jpeg"))) tellNoPicker(context)
    }
    val orgLabel by androidx.compose.runtime.produceState<String?>(null) {
        value = com.geotagcamera.geotagginglocationonphoto.stamp.StampPreferences(context).fields
            .first().orgLabel.ifBlank { null }
    }
    val tileStatus by viewModel.tileStatus.collectAsStateWithLifecycle()
    val consent by viewModel.deleteConsent.collectAsStateWithLifecycle()
    var selected by rememberSaveable { mutableStateOf<Set<Long>>(emptySet()) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    val selecting = selected.isNotEmpty()
    val photos = shown?.photos

    val pickToVerify = com.geotagcamera.geotagginglocationonphoto.ui.common.rememberVerifyPicker { uri -> onVerifyExternal(uri.toString()) }
    val consentLauncher = rememberLauncherForActivityResult(ActivityResultContracts.StartIntentSenderForResult()) { result ->
        viewModel.onDeleteConsentResult(result.resultCode == Activity.RESULT_OK)
    }
    LaunchedEffect(consent) {
        // Cleared before launching, so a recreated screen doesn't show the prompt a second time.
        consent?.let {
            viewModel.onDeleteConsentLaunched()
            consentLauncher.launch(IntentSenderRequest.Builder(it).build())
        }
    }
    // Drop selections for photos that no longer exist.
    LaunchedEffect(photos) {
        val ids = photos?.map { it.id }?.toSet() ?: return@LaunchedEffect
        if (!ids.containsAll(selected)) selected = selected intersect ids
    }
    BackHandler(enabled = searchOpen && !selecting) { searchOpen = false; viewModel.setSearch("") }
    BackHandler(enabled = selecting) { selected = emptySet() }

    AppScaffold(
        snackbarHostState = snackbar,
        title = if (selecting) trn(selected.size, "{0} selected", "{0} selected") else tr("Gallery"),
        onBack = { if (selecting) selected = emptySet() else onBack() },
        backIcon = if (selecting) Icons.Filled.Close else Icons.AutoMirrored.Filled.ArrowBack,
        backDescription = if (selecting) tr("Clear selection") else tr("Back"),
        actions = {
            // Export and report act on the selection if there is one, else on what the filter shows.
            val scope = photos.orEmpty().let { list -> if (selecting) list.filter { it.id in selected } else list }
            if (selecting) {
                IconButton(onClick = { moveDialog = true }) {
                    Icon(Icons.AutoMirrored.Outlined.DriveFileMove, contentDescription = tr("Move to project"))
                }
                IconButton(onClick = { selected = photos.orEmpty().map { it.id }.toSet() }) {
                    Icon(Icons.Outlined.SelectAll, contentDescription = tr("Select all"))
                }
                IconButton(onClick = {
                    val uris = photos.orEmpty().filter { it.id in selected }.map { it.filePath }
                    if (uris.isNotEmpty()) shareMultiple(context, uris)
                }) { Icon(Icons.Outlined.Share, contentDescription = tr("Share")) }
                IconButton(onClick = { confirmDelete = true }) {
                    Icon(Icons.Outlined.Delete, contentDescription = tr("Delete"))
                }
            }
            if (!selecting && hasPhotos == true) {
                IconButton(onClick = { if (searchOpen) viewModel.setSearch(""); searchOpen = !searchOpen }) {
                    Icon(Icons.Outlined.Search, contentDescription = if (searchOpen) tr("Close search") else tr("Search photos"))
                }
                IconButton(onClick = onOpenMap) { Icon(Icons.Outlined.Map, contentDescription = tr("Photo map")) }
            }
            if (hasPhotos != null) {
                Box {
                    IconButton(onClick = { menuOpen = true }) { Icon(Icons.Outlined.MoreVert, contentDescription = tr("More")) }
                    DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                        DropdownMenuItem(
                            text = { Text(tr("Export locations")) },
                            leadingIcon = { Icon(Icons.Outlined.FileDownload, contentDescription = null) },
                            enabled = scope.isNotEmpty(),
                            onClick = { menuOpen = false; pickFormat = true }
                        )
                        DropdownMenuItem(
                            text = { Text(tr("PDF report")) },
                            leadingIcon = { Icon(Icons.Outlined.PictureAsPdf, contentDescription = null) },
                            enabled = scope.isNotEmpty(),
                            onClick = { menuOpen = false; viewModel.buildReport(scope, viewModel.scopeTitle(), orgLabel) }
                        )
                        DropdownMenuItem(
                            text = { Text(tr("Import photos")) },
                            leadingIcon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null) },
                            onClick = { menuOpen = false; importAccess.launch(android.Manifest.permission.ACCESS_MEDIA_LOCATION) }
                        )
                        DropdownMenuItem(
                            text = { Text(tr("Verify a photo")) },
                            leadingIcon = { Icon(Icons.Outlined.VerifiedUser, contentDescription = null) },
                            onClick = { menuOpen = false; pickToVerify() }
                        )
                        DropdownMenuItem(
                            text = { Text(tr("Manage projects")) },
                            leadingIcon = { Icon(Icons.Outlined.Folder, contentDescription = null) },
                            onClick = { menuOpen = false; manageProjects = true }
                        )
                    }
                }
            }
        },
        floatingActionButton = {
            if (!selecting && !photos.isNullOrEmpty()) {
                ExtendedFloatingActionButton(
                    onClick = onBack,
                    text = { Text(tr("Camera")) },
                    icon = { Icon(Icons.Outlined.PhotoCamera, contentDescription = null) }
                )
            }
        }
    ) { scaffoldPadding ->
        // Once there are photos, the search field and a chip row sit under the top bar and the grid fills the space below it.
        val showFilters = hasPhotos == true
        val layoutDirection = LocalLayoutDirection.current
        val padding = PaddingValues(
            start = scaffoldPadding.calculateStartPadding(layoutDirection),
            end = scaffoldPadding.calculateEndPadding(layoutDirection),
            bottom = scaffoldPadding.calculateBottomPadding()
        )
        Column(Modifier.fillMaxSize().padding(top = scaffoldPadding.calculateTopPadding())) {
            if (showFilters) {
                Box(Modifier.padding(start = padding.calculateStartPadding(layoutDirection), end = padding.calculateEndPadding(layoutDirection))) {
                    Column {
                        if (searchOpen) GallerySearchField(search, viewModel::setSearch)
                        GalleryFilterRow(
                            projects, filter, viewModel::setFilter, dates, viewModel::setDates, newestFirst, viewModel::setNewestFirst
                        )
                    }
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                GalleryContent(
                    days = shown?.days,
                    emptyText = when {
                        hasPhotos != true -> null
                        search.isNotBlank() || dates.preset != DatePreset.ANY -> tr("No photos match. Change the search, dates or project.")
                        else -> tr("No photos here yet. Choose this project under the viewfinder before shooting, or select photos and move them here.")
                    },
                    padding = padding,
                    tileStatus = { tileStatus[it] ?: TileStatus.UNKNOWN },
                    selected = selected,
                    onTilesVisible = viewModel::onTilesVisible,
                    onToggle = { selected = selected.toggle(it) },
                    onOpenPhoto = onOpenPhoto,
                    onOpenCamera = onBack,
                    onVerify = pickToVerify,
                    onShowAll = {
                        searchOpen = false
                        viewModel.setSearch(""); viewModel.setDates(DateChoice(DatePreset.ANY)); viewModel.setFilter(GalleryFilter.All)
                    }
                )
            }
        }
    }

    if (pickFormat) {
        val scope = photos.orEmpty().let { list -> if (selecting) list.filter { it.id in selected } else list }
        ExportFormatDialog(
            count = scope.size,
            onPick = { format -> pickFormat = false; viewModel.exportLocations(format, scope, viewModel.scopeTitle()) },
            onDismiss = { pickFormat = false }
        )
    }
    if (moveDialog) {
        MoveToProjectDialog(
            projects = projects,
            count = selected.size,
            onMove = { id -> viewModel.moveToProject(selected, id); moveDialog = false; selected = emptySet() },
            onCreate = { name -> viewModel.createProjectAndMove(name, selected).also { if (it == null) selected = emptySet() } },
            onDismiss = { moveDialog = false }
        )
    }
    if (manageProjects) {
        ManageProjectsDialog(
            projects = projects,
            onRename = viewModel::renameProject,
            onArchive = viewModel::setArchived,
            onDelete = viewModel::deleteProject,
            onDismiss = { manageProjects = false }
        )
    }
    val foreign by viewModel.foreignPhotos.collectAsStateWithLifecycle()
    if (foreign.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = viewModel::skipForeignPhotos,
            icon = { Icon(Icons.Outlined.AddPhotoAlternate, contentDescription = null) },
            title = { Text(trn(foreign.size, "Stamp {0} photo from another camera app?", "Stamp {0} photos from other camera apps?")) },
            text = { Text(tr("The app makes a stamped copy with the location and date saved in the photo. Your original stays as it is. The stamp says where the copy was imported from and that it is not verified, because this app did not take the photo.")) },
            confirmButton = { TextButton(onClick = viewModel::stampForeignPhotos) { Text(tr("Make stamped copies")) } },
            dismissButton = { TextButton(onClick = viewModel::skipForeignPhotos) { Text(tr("Skip")) } }
        )
    }
    ExportProgressDialog(
        state = exportState,
        onShare = { ready ->
            runCatching { com.geotagcamera.geotagginglocationonphoto.export.ExportFiles.share(context, ready.file, ready.mimeType, ready.title) }
            viewModel.dismissExport()
        },
        onDismiss = viewModel::dismissExport
    )

    if (confirmDelete) {
        val count = selected.size
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            icon = { Icon(Icons.Outlined.Delete, contentDescription = null) },
            title = { Text(if (count == 1) tr("Delete this photo?") else trn(count, "Delete {0} photo?", "Delete {0} photos?")) },
            text = { Text(tr("They will be removed from this device's gallery as well. This can't be undone. Imported photos only leave this list; their files stay.")) },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.delete(photos.orEmpty().filter { it.id in selected })
                    selected = emptySet()
                    confirmDelete = false
                }) { Text(if (count == 1) tr("Delete photo") else tr("Delete photos"), color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { confirmDelete = false }) { Text(tr("Keep")) } }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun GalleryContent(
    days: List<Pair<LocalDate, List<PhotoEntity>>>?,
    /** Shown when the filters leave nothing; null when the app has no photos at all. */
    emptyText: String?,
    padding: PaddingValues,
    tileStatus: (Long) -> TileStatus,
    selected: Set<Long>,
    onTilesVisible: (List<Long>) -> Unit,
    onToggle: (Long) -> Unit,
    onOpenPhoto: (Long) -> Unit,
    onOpenCamera: () -> Unit,
    onVerify: () -> Unit,
    onShowAll: () -> Unit
) {
    val selecting = selected.isNotEmpty()
    when {
        days == null -> Box(Modifier.fillMaxSize().padding(padding), Alignment.Center) { CircularProgressIndicator() }
        days.isEmpty() && emptyText != null -> Box(Modifier.fillMaxSize().padding(padding).padding(32.dp), Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    emptyText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(16.dp))
                OutlinedButton(onClick = onShowAll) { Text(tr("Show all photos")) }
            }
        }
        days.isEmpty() -> EmptyGallery(
            modifier = Modifier.padding(padding),
            onOpenCamera = onOpenCamera,
            onVerify = onVerify
        )
        else -> {
            val gridState = rememberLazyGridState()
            // Only what's on screen gets verified; the view model adds the tiles a short scroll away.
            LaunchedEffect(gridState) {
                snapshotFlow { gridState.layoutInfo.visibleItemsInfo.mapNotNull { it.key as? Long } }
                    .distinctUntilChanged()
                    .collect { onTilesVisible(it) }
            }
            val layoutDirection = LocalLayoutDirection.current
            LazyVerticalGrid(
                columns = GridCells.Adaptive(112.dp),
                state = gridState,
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(
                    // Landscape: keep tiles clear of the camera cutout and the side navigation bar.
                    start = padding.calculateStartPadding(layoutDirection) + 12.dp,
                    end = padding.calculateEndPadding(layoutDirection) + 12.dp,
                    bottom = padding.calculateBottomPadding() + 88.dp
                ),
                horizontalArrangement = Arrangement.spacedBy(4.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                days.forEach { (day, dayPhotos) ->
                    item(key = "header_$day", span = { GridItemSpan(maxLineSpan) }) {
                        Text(
                            dayLabel(day),
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.padding(start = 4.dp, top = 12.dp, bottom = 6.dp)
                        )
                    }
                    items(dayPhotos, key = { it.id }) { photo ->
                        PhotoTile(
                            photo = photo,
                            status = tileStatus(photo.id),
                            selecting = selecting,
                            isSelected = photo.id in selected,
                            onClick = {
                                if (selecting) onToggle(photo.id)
                                else onOpenPhoto(photo.id)
                            },
                            onLongClick = { onToggle(photo.id) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun EmptyGallery(modifier: Modifier, onOpenCamera: () -> Unit, onVerify: () -> Unit) {
    Box(modifier.fillMaxSize().padding(32.dp), contentAlignment = Alignment.Center) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.widthIn(max = 360.dp).verticalScroll(rememberScrollState())
        ) {
            Icon(
                Icons.Outlined.PhotoLibrary,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(56.dp)
            )
            Spacer(Modifier.height(16.dp))
            Text(tr("Your first photo goes here."), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            Text(
                tr("Photos you take appear here with their location stamp and proof."),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(24.dp))
            androidx.compose.material3.Button(
                onClick = onOpenCamera,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) { Text(tr("Take a photo")) }
            Spacer(Modifier.height(10.dp))
            OutlinedButton(
                onClick = onVerify,
                modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp)
            ) { Text(tr("Verify a photo you received")) }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun PhotoTile(
    photo: PhotoEntity,
    status: TileStatus,
    selecting: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    Box(
        modifier = modifier
            .aspectRatio(1f)
            .clip(RoundedCornerShape(6.dp))
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .combinedClickable(
                onClick = onClick,
                onClickLabel = if (!selecting) tr("Open") else if (isSelected) tr("Deselect") else tr("Select"),
                onLongClick = onLongClick,
                onLongClickLabel = tr("Select")
            )
            // TalkBack announces "selected" / "not selected" while choosing photos.
            .then(if (selecting) Modifier.semantics { selected = isSelected } else Modifier)
    ) {
        AsyncImage(
            model = remember(photo.filePath) { thumbnailRequest(context, photo.filePath) },
            contentDescription = photo.address ?: tr("Photo"),
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize().padding(if (isSelected) 8.dp else 0.dp).clip(RoundedCornerShape(4.dp))
        )
        when (status) {
            TileStatus.VERIFIED -> StatusBadge(Icons.Filled.Verified, ProofColors.verified, tr("Verified"))
            TileStatus.TAMPERED -> StatusBadge(Icons.Filled.ErrorOutline, MaterialTheme.colorScheme.error, tr("Edited since capture"))
            else -> Unit
        }
        if (selecting) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(6.dp)
                    .size(22.dp)
                    .clip(CircleShape)
                    .background(if (isSelected) MaterialTheme.colorScheme.primary else Color.Black.copy(alpha = 0.25f))
                    .border(1.5.dp, Color.White, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                if (isSelected) {
                    Icon(
                        Icons.Filled.CheckCircle,
                        contentDescription = tr("Selected"),
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(22.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun androidx.compose.foundation.layout.BoxScope.StatusBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color,
    description: String
) {
    Box(
        modifier = Modifier
            .align(Alignment.BottomEnd)
            .padding(5.dp)
            .size(20.dp)
            .clip(CircleShape)
            .background(Color.White.copy(alpha = 0.92f)),
        contentAlignment = Alignment.Center
    ) {
        Icon(icon, contentDescription = description, tint = tint, modifier = Modifier.size(16.dp))
    }
}

private fun Set<Long>.toggle(id: Long): Set<Long> = if (id in this) this - id else this + id

/** "Today", "Yesterday", or a date like "Mon, 12 Oct 2026". */
private fun dayLabel(day: LocalDate): String {
    val today = LocalDate.now()
    return when (day) {
        today -> tr("Today")
        today.minusDays(1) -> tr("Yesterday")
        else -> day.format(DateTimeFormatter.ofPattern("EEE, d MMM yyyy", Lang.locale))
    }
}

private fun shareMultiple(context: Context, uriStrings: List<String>) {
    val intent = if (uriStrings.size == 1) {
        Intent(Intent.ACTION_SEND).apply {
            type = "image/jpeg"
            putExtra(Intent.EXTRA_STREAM, Uri.parse(uriStrings.first()))
        }
    } else {
        Intent(Intent.ACTION_SEND_MULTIPLE).apply {
            type = "image/jpeg"
            putParcelableArrayListExtra(Intent.EXTRA_STREAM, ArrayList(uriStrings.map { Uri.parse(it) }))
        }
    }.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    // The chooser previews the photos: it needs the grant too, which travels with ClipData.
    intent.clipData = ClipData.newRawUri(null, Uri.parse(uriStrings.first())).apply {
        uriStrings.drop(1).forEach { addItem(ClipData.Item(Uri.parse(it))) }
    }
    // Too many photos at once, or an imported one whose access is gone, makes Android refuse.
    runCatching { context.startActivity(Intent.createChooser(intent, tr("Share photos"))) }
        .onFailure { AppErrors.report(tr("Couldn't share these photos. Try fewer at once.")) }
}
