package com.droidforge

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.Divider
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val WorkspaceGreen = Color(0xFF69E59A)
private val WorkspaceBg = Color(0xFF101512)
private val WorkspaceSurface = Color(0xFF1B241F)
private val WorkspaceMuted = Color(0xFFB2C0B7)

private enum class EntryFilter(val label: String) {
    ALL("All"), TEXT("Text"), XML("XML"), SMALI("Smali"), DEX("DEX"), IMAGES("Images"), ARCHIVES("Archives"), BINARY("Binary")
}

private enum class EntrySort(val label: String) {
    NAME("Name"), SIZE("Size"), MODIFIED("Modified")
}

private data class WorkspaceEntry(val file: File, val relativePath: String) {
    val isDirectory: Boolean get() = file.isDirectory
    val size: Long get() = if (isDirectory) 0L else file.length()
}

private val textExtensions = setOf(
    "xml", "txt", "json", "yaml", "yml", "properties", "smali", "html", "htm", "js", "kt", "java",
    "mf", "md", "css", "scss", "gradle", "kts", "pro", "cfg", "ini", "csv", "sh", "bat", "toml", "xml"
)
private val imageExtensions = setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg")
private val archiveExtensions = setOf("zip", "apk", "jar", "aar", "7z", "rar", "tar", "gz")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun WorkspaceScreen(
    root: File,
    projectName: String,
    onBack: () -> Unit,
    isHome: Boolean = false,
    onSelectApk: () -> Unit = {},
    onOpenApkFile: (File) -> Unit = {},
    onOpenApkUri: (Uri) -> Unit = {},
    onOpenDexFile: (File, File) -> Unit = { _, _ -> },
    onOpenApkEngineering: (File) -> Unit = {}
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val storagePreferences = remember(context) {
        context.getSharedPreferences("droidforge_storage", Context.MODE_PRIVATE)
    }
    var persistedTreeUri by remember(context) {
        mutableStateOf(storagePreferences.getString("device_tree_uri", null))
    }
    var showDeviceStorage by remember { mutableStateOf(false) }
    val deviceTreePicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri: Uri? ->
        if (uri != null) {
            val flags = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
            runCatching { context.contentResolver.takePersistableUriPermission(uri, flags) }
            persistedTreeUri = uri.toString()
            storagePreferences.edit().putString("device_tree_uri", uri.toString()).apply()
            showDeviceStorage = true
        }
    }
    fun browseDeviceStorage() {
        if (persistedTreeUri != null) showDeviceStorage = true else deviceTreePicker.launch(null)
    }
    var currentDir by remember(root.absolutePath) { mutableStateOf(root) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(EntryFilter.ALL) }
    var sort by remember { mutableStateOf(EntrySort.NAME) }
    var sortMenu by remember { mutableStateOf(false) }
    var refreshToken by remember { mutableStateOf(0) }
    val selected = remember { mutableStateListOf<String>() }
    var clipboard by remember { mutableStateOf<List<File>>(emptyList()) }
    var clipboardIsCut by remember { mutableStateOf(false) }
    var showCreateMenu by remember { mutableStateOf(false) }
    var createDialog by remember { mutableStateOf<String?>(null) }
    var nameInput by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<File?>(null) }
    var deleteDialog by remember { mutableStateOf(false) }
    var infoTarget by remember { mutableStateOf<File?>(null) }
    var editorTarget by remember { mutableStateOf<File?>(null) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    LaunchedEffect(statusMessage) {
        val message = statusMessage ?: return@LaunchedEffect
        delay(3500)
        if (statusMessage == message) statusMessage = null
    }
    var showBookmarks by remember { mutableStateOf(false) }
    var showRecent by remember { mutableStateOf(false) }
    var bookmarks by remember(root.absolutePath) {
        mutableStateOf(loadBookmarks(context, root))
    }
    var pendingExport by remember { mutableStateOf<File?>(null) }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        val source = pendingExport
        if (uri != null && source != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            FileInputStream(source).use { it.copyTo(output, 64 * 1024) }
                        } ?: error("Could not open export destination")
                    }
                }
                statusMessage = result.fold(
                    onSuccess = { "Exported ${source.name}" },
                    onFailure = { "Export failed: ${it.message}" }
                )
            }
        }
        pendingExport = null
    }

    val importLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) {
            val destinationDirectory = currentDir
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        val displayName = queryDisplayName(context, uri) ?: "imported-file"
                        val safeName = safeFileName(displayName)
                        val destination = uniqueDestination(destinationDirectory, safeName)
                        context.contentResolver.openInputStream(uri)?.use { input ->
                            FileOutputStream(destination).use { output -> input.copyTo(output, 64 * 1024) }
                        } ?: error("Could not read selected file")
                        destination
                    }
                }
                result.onSuccess {
                    refreshToken++
                    statusMessage = "Imported ${it.name}"
                }.onFailure {
                    statusMessage = "Import failed: ${it.message}"
                }
            }
        }
    }

    if (showDeviceStorage && persistedTreeUri != null) {
        DeviceStorageScreen(
            treeUri = Uri.parse(persistedTreeUri!!),
            onBack = { showDeviceStorage = false },
            onChangeLocation = { deviceTreePicker.launch(null) },
            onOpenApk = onOpenApkUri,
            onImportFile = { sourceUri, displayName ->
                val destinationDirectory = currentDir
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) {
                            val destination = uniqueDestination(destinationDirectory, safeFileName(displayName))
                            context.contentResolver.openInputStream(sourceUri)?.use { input ->
                                FileOutputStream(destination).use { output -> input.copyTo(output, 64 * 1024) }
                            } ?: error("Could not read selected file")
                            destination
                        }
                    }
                    result.onSuccess {
                        refreshToken++
                        statusMessage = "Imported ${it.name} into workspace"
                    }.onFailure {
                        statusMessage = "Import failed: ${it.message}"
                    }
                    showDeviceStorage = false
                }
            }
        )
        return
    }

    BackHandler(enabled = editorTarget == null && (!isHome || currentDir != root || showBookmarks || showRecent)) {
        if (showBookmarks || showRecent) {
            showBookmarks = false
            showRecent = false
        } else if (currentDir != root) {
            currentDir = currentDir.parentFile ?: root
            selected.clear()
        } else onBack()
    }

    var allFiles by remember(root.absolutePath) { mutableStateOf<List<WorkspaceEntry>>(emptyList()) }
    var isLoadingFiles by remember { mutableStateOf(true) }
    var projectFileCount by remember(root.absolutePath) { mutableStateOf(0) }
    var projectBytes by remember(root.absolutePath) { mutableStateOf(0L) }

    // File enumeration and sorting can be expensive for large APKs. Never run it on the UI thread.
    LaunchedEffect(
        root.absolutePath, currentDir.absolutePath, query, filter, sort, refreshToken,
        showBookmarks, showRecent, bookmarks
    ) {
        isLoadingFiles = true
        val bookmarkSnapshot = bookmarks.toSet()
        val querySnapshot = query
        val filterSnapshot = filter
        val sortSnapshot = sort
        val currentPath = currentDir.absolutePath
        val result = runCatching {
            withContext(Dispatchers.IO) {
            val source: Sequence<File> = when {
                showBookmarks -> bookmarkSnapshot.asSequence()
                    .mapNotNull { path -> File(path).takeIf {
                        it.exists() && runCatching { it.canonicalPath.startsWith(root.canonicalPath) }.getOrDefault(false)
                    } }
                showRecent -> loadRecent(context, root).asSequence()
                    .mapNotNull { path -> File(path).takeIf { it.exists() } }
                querySnapshot.isNotBlank() -> root.walkTopDown().maxDepth(20)
                    .onEnter { directory ->
                        directory == root || (!directory.name.startsWith(".droidforge-") && !directory.name.startsWith("."))
                    }
                    .filter { it.isFile || it.isDirectory }
                    .filter { file ->
                        file == root || file.relativeTo(root).path.split(File.separator)
                            .none { part -> part.startsWith(".droidforge-") || (part.startsWith(".") && part != ".") }
                    }
                else -> File(currentPath).listFiles()?.asSequence() ?: emptySequence()
            }

            source.map { WorkspaceEntry(it, runCatching { it.relativeTo(root).invariantSeparatorsPath }.getOrDefault(it.name)) }
                .filter { entry ->
                    val isInternal = entry.relativePath.split('/').any {
                        it == ".droidforge-original" || it.startsWith(".droidforge-")
                    }
                    val nameMatches = querySnapshot.isBlank() ||
                        entry.file.name.contains(querySnapshot, ignoreCase = true) ||
                        entry.relativePath.contains(querySnapshot, ignoreCase = true)
                    val typeMatches = when (filterSnapshot) {
                        EntryFilter.ALL -> true
                        EntryFilter.TEXT -> entry.isDirectory || entry.file.extension.lowercase(Locale.ROOT) in textExtensions
                        EntryFilter.XML -> entry.isDirectory || entry.file.extension.equals("xml", true)
                        EntryFilter.SMALI -> entry.isDirectory || entry.file.extension.equals("smali", true)
                        EntryFilter.DEX -> entry.isDirectory || entry.file.extension.equals("dex", true)
                        EntryFilter.IMAGES -> entry.isDirectory || entry.file.extension.lowercase(Locale.ROOT) in imageExtensions
                        EntryFilter.ARCHIVES -> entry.isDirectory || entry.file.extension.lowercase(Locale.ROOT) in archiveExtensions
                        EntryFilter.BINARY -> entry.isDirectory || entry.file.extension.lowercase(Locale.ROOT).let {
                            it !in textExtensions && it !in imageExtensions && it !in archiveExtensions
                        }
                    }
                    !isInternal && nameMatches && typeMatches
                }
                .sortedWith(
                    when (sortSnapshot) {
                        EntrySort.NAME -> compareBy<WorkspaceEntry> { !it.isDirectory }.thenBy { it.file.name.lowercase(Locale.ROOT) }
                        EntrySort.SIZE -> compareBy<WorkspaceEntry> { !it.isDirectory }.thenByDescending { it.size }
                        EntrySort.MODIFIED -> compareBy<WorkspaceEntry> { !it.isDirectory }.thenByDescending { it.file.lastModified() }
                    }
                )
                .take(5000)
                .toList()
            }
        }.getOrElse {
            statusMessage = "Could not load workspace: ${it.message ?: "Unknown error"}"
            emptyList()
        }
        allFiles = result
        isLoadingFiles = false
    }

    // Project totals are also calculated off the main thread and cached between recompositions.
    LaunchedEffect(root.absolutePath, refreshToken, isHome) {
        val stats = runCatching { withContext(Dispatchers.IO) {
            if (isHome) {
                // The home screen is a project library. Count only its immediate entries;
                // do not recursively scan every decoded APK during application startup.
                val projects = root.listFiles()?.count { it.name != ".nomedia" } ?: 0
                projects to 0L
            } else {
                var count = 0
                var bytes = 0L
                root.walkTopDown().maxDepth(24)
                    .onEnter { directory ->
                        directory == root || (!directory.name.startsWith(".droidforge-") && !directory.name.startsWith("."))
                    }
                    .forEach { file ->
                        if (file.isFile && !file.relativeTo(root).path.split(File.separator).any { it.startsWith(".droidforge-") }) {
                            count++
                            bytes += file.length()
                        }
                    }
                count to bytes
            }
        } }.getOrDefault(0 to 0L)
        projectFileCount = stats.first
        projectBytes = stats.second
    }

    fun refresh() {
        refreshToken++
        selected.clear()
    }

    fun toggleBookmark(file: File) {
        val updated = bookmarks.toMutableSet()
        if (!updated.add(file.absolutePath)) updated.remove(file.absolutePath)
        bookmarks = updated
        saveBookmarks(context, root, updated)
        statusMessage = if (file.absolutePath in updated) "Bookmark added" else "Bookmark removed"
    }

    fun pasteClipboard() {
        if (clipboard.isEmpty()) return
        val sourceItems = clipboard.toList()
        val cut = clipboardIsCut
        val destinationDirectory = currentDir
        statusMessage = "Copying ${sourceItems.size} item(s)…"
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                var count = 0
                val errors = mutableListOf<String>()
                sourceItems.forEach { source ->
                    runCatching {
                        if (cut && source.parentFile?.canonicalPath == destinationDirectory.canonicalPath) {
                            count++
                        } else {
                            val destination = uniqueDestination(destinationDirectory, source.name)
                            if (source.isDirectory && destination.canonicalPath.startsWith(source.canonicalPath + File.separator)) {
                                error("Cannot paste a folder into itself")
                            }
                            if (cut) {
                                if (!source.renameTo(destination)) {
                                    source.copyRecursively(destination, overwrite = false)
                                    source.deleteRecursively()
                                }
                            } else if (source.isDirectory) {
                                source.copyRecursively(destination, overwrite = false)
                            } else {
                                source.copyTo(destination, overwrite = false)
                            }
                            count++
                        }
                    }.onFailure { errors += "Could not paste ${source.name}: ${it.message}" }
                }
                count to errors
            }
            clipboard = emptyList()
            clipboardIsCut = false
            refresh()
            statusMessage = if (result.second.isEmpty()) {
                "Pasted ${result.first} item(s)"
            } else {
                "Pasted ${result.first}; ${result.second.size} failed: ${result.second.first()}"
            }
        }
    }

    Scaffold(
        containerColor = WorkspaceBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(if (isHome) "DroidForge" else projectName, color = Color.White, fontWeight = FontWeight.Bold, fontSize = 19.sp)
                        Text(if (isHome) "FILE MANAGER  •  PROJECT LIBRARY" else "PROJECT WORKSPACE", color = WorkspaceMuted, fontSize = 9.sp, maxLines = 1, letterSpacing = 1.1.sp)
                    }
                },
                navigationIcon = {
                    if (isHome) {
                        Icon(Icons.Filled.Android, contentDescription = "DroidForge", tint = WorkspaceGreen, modifier = Modifier.padding(horizontal = 12.dp).size(27.dp))
                    } else {
                        IconButton(onClick = {
                            if (showBookmarks || showRecent) {
                                showBookmarks = false; showRecent = false
                            } else if (currentDir != root) {
                                currentDir = currentDir.parentFile ?: root
                                selected.clear()
                            } else onBack()
                        }) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = WorkspaceGreen) }
                    }
                },
                actions = {
                    IconButton(onClick = onSelectApk) {
                        Icon(Icons.Filled.Archive, contentDescription = "Open APK", tint = WorkspaceGreen)
                    }
                    if (!isHome) {
                        IconButton(onClick = { onOpenApkEngineering(root) }) {
                            Icon(Icons.Filled.Build, contentDescription = "APK Engineering", tint = WorkspaceGreen)
                        }
                    }
                    IconButton(onClick = { browseDeviceStorage() }) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Browse device storage", tint = WorkspaceGreen)
                    }
                    IconButton(onClick = { toggleBookmark(currentDir) }) {
                        Icon(if (currentDir.absolutePath in bookmarks) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = "Bookmark folder", tint = WorkspaceGreen)
                    }
                    IconButton(onClick = { refresh() }) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = WorkspaceGreen) }
                    Box {
                        IconButton(onClick = { sortMenu = true }) { Icon(Icons.Filled.Sort, contentDescription = "Sort", tint = WorkspaceGreen) }
                        DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                            EntrySort.values().forEach { option ->
                                DropdownMenuItem(text = { Text("Sort by ${option.label}") }, onClick = { sort = option; sortMenu = false })
                            }
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WorkspaceBg)
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                Text(
                    if (showBookmarks) "BOOKMARKS" else if (showRecent) "RECENT FILES" else "/${currentDir.relativeTo(root).invariantSeparatorsPath.let { if (it == ".") "" else it } }",
                    color = WorkspaceGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f), maxLines = 2
                )
                Text("${allFiles.size} items", color = WorkspaceMuted, fontSize = 10.sp)
            }

            if (isHome) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2A22)),
                    shape = RoundedCornerShape(17.dp)
                ) {
                    Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Android, contentDescription = null, tint = WorkspaceGreen, modifier = Modifier.size(22.dp))
                            Text("  YOUR APK WORKSPACE", color = WorkspaceGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        }
                        Text("Browse projects. Open APKs. Edit files.", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold)
                        Text("Choose an APK from your device or open one already imported into this workspace.", color = WorkspaceMuted, fontSize = 11.sp, lineHeight = 16.sp)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = onSelectApk,
                                modifier = Modifier.weight(1f),
                                colors = ButtonDefaults.buttonColors(containerColor = WorkspaceGreen, contentColor = Color(0xFF062012))
                            ) {
                                Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open APK", fontWeight = FontWeight.Bold, fontSize = 12.sp)
                            }
                            OutlinedButton(
                                onClick = { importLauncher.launch(arrayOf("*/*")) },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                                Spacer(Modifier.width(5.dp))
                                Text("Import file", fontSize = 12.sp)
                            }
                        }
                        OutlinedButton(
                            onClick = { browseDeviceStorage() },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(7.dp))
                            Text(if (persistedTreeUri == null) "Browse device storage" else "Continue browsing device storage")
                        }
                    }
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it; showBookmarks = false; showRecent = false },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search files and folders…", color = WorkspaceMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = WorkspaceGreen) },
                trailingIcon = { if (query.isNotEmpty()) IconButton(onClick = { query = "" }) { Icon(Icons.Filled.Close, contentDescription = "Clear") } },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = WorkspaceGreen,
                    unfocusedBorderColor = Color(0xFF35443A),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = WorkspaceGreen
                )
            )

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                EntryFilter.values().forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label, fontSize = 11.sp) }
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(7.dp)) {
                OutlinedButton(onClick = { showBookmarks = true; showRecent = false; query = "" }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Bookmarks", fontSize = 11.sp)
                }
                OutlinedButton(onClick = { showRecent = true; showBookmarks = false; query = "" }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(5.dp)); Text("Recent", fontSize = 11.sp)
                }
                Box {
                    OutlinedButton(onClick = { showCreateMenu = true }) {
                        Icon(Icons.Filled.CreateNewFolder, contentDescription = null, modifier = Modifier.size(16.dp)); Spacer(Modifier.width(4.dp)); Text("New", fontSize = 11.sp)
                    }
                    DropdownMenu(expanded = showCreateMenu, onDismissRequest = { showCreateMenu = false }) {
                        DropdownMenuItem(text = { Text("New folder") }, onClick = { showCreateMenu = false; nameInput = ""; createDialog = "folder" })
                        DropdownMenuItem(text = { Text("New text file") }, onClick = { showCreateMenu = false; nameInput = ""; createDialog = "file" })
                        DropdownMenuItem(text = { Text("Import file") }, onClick = { showCreateMenu = false; importLauncher.launch(arrayOf("*/*")) })
                    }
                }
            }

            if (selected.isNotEmpty()) {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF24372B))) {
                    Row(Modifier.fillMaxWidth().padding(horizontal = 6.dp, vertical = 3.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("${selected.size} selected", color = Color.White, fontSize = 11.sp, modifier = Modifier.weight(1f))
                        IconButton(onClick = { clipboard = selected.map { File(it) }; clipboardIsCut = false; statusMessage = "Copied ${clipboard.size} item(s)" }) { Icon(Icons.Filled.ContentCopy, contentDescription = "Copy", tint = WorkspaceGreen) }
                        IconButton(onClick = { clipboard = selected.map { File(it) }; clipboardIsCut = true; statusMessage = "Cut ${clipboard.size} item(s)" }) { Icon(Icons.Filled.ContentCut, contentDescription = "Cut", tint = WorkspaceGreen) }
                        IconButton(onClick = {
                            if (selected.size == 1) {
                                renameTarget = File(selected.first())
                                nameInput = renameTarget?.name.orEmpty()
                            } else statusMessage = "Select one item to rename"
                        }) { Icon(Icons.Filled.Edit, contentDescription = "Rename", tint = WorkspaceGreen) }
                        IconButton(onClick = { deleteDialog = true }) { Icon(Icons.Filled.Delete, contentDescription = "Delete", tint = Color(0xFFFF8A80)) }
                        IconButton(onClick = { pendingExport = selected.map { File(it) }.firstOrNull { it.isFile }; pendingExport?.let { exportLauncher.launch(it.name) } ?: run { statusMessage = "Select one file to export" } }) { Icon(Icons.Filled.Download, contentDescription = "Export", tint = WorkspaceGreen) }
                        IconButton(onClick = { selected.clear() }) { Icon(Icons.Filled.Close, contentDescription = "Clear selection", tint = WorkspaceMuted) }
                    }
                }
            }

            if (clipboard.isNotEmpty()) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("${clipboard.size} item(s) ${if (clipboardIsCut) "cut" else "copied"}", color = WorkspaceMuted, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { pasteClipboard() }) { Icon(Icons.Filled.ContentPaste, contentDescription = null); Text("Paste", color = WorkspaceGreen) }
                }
            }

            if (statusMessage != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(statusMessage!!, color = WorkspaceGreen, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { statusMessage = null }) { Text("Dismiss", color = WorkspaceMuted, fontSize = 10.sp) }
                }
            }

            if (isLoadingFiles && allFiles.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        androidx.compose.material3.CircularProgressIndicator(color = WorkspaceGreen)
                        Text("Loading workspace…", color = WorkspaceMuted, fontSize = 12.sp)
                    }
                }
            } else if (allFiles.isEmpty()) {
                Box(Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = WorkspaceMuted, modifier = Modifier.size(42.dp))
                        Text(
                            if (isHome && query.isBlank() && filter == EntryFilter.ALL) "No APK projects yet" else "No matching files",
                            color = Color.White,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            if (isHome && query.isBlank() && filter == EntryFilter.ALL)
                                "Open an APK, import a file, or browse device storage to get started."
                            else "Try another filter or search term.",
                            color = WorkspaceMuted,
                            fontSize = 12.sp
                        )
                    }
                }
            } else {
                LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(allFiles, key = { it.file.absolutePath }) { entry ->
                        WorkspaceFileRow(
                            entry = entry,
                            selected = entry.file.absolutePath in selected,
                            bookmarked = entry.file.absolutePath in bookmarks,
                            onToggleSelect = {
                                val path = entry.file.absolutePath
                                if (path in selected) selected.remove(path) else selected.add(path)
                            },
                            onOpen = {
                                if (entry.isDirectory) {
                                    currentDir = entry.file
                                    showBookmarks = false; showRecent = false; query = ""; selected.clear()
                                } else if (entry.file.extension.equals("apk", ignoreCase = true)) {
                                    onOpenApkFile(entry.file)
                                } else if (entry.file.extension.equals("dex", ignoreCase = true)) {
                                    onOpenDexFile(entry.file, currentDir)
                                } else if (isEditableText(entry.file)) {
                                    editorTarget = entry.file
                                    addRecent(context, root, entry.file)
                                } else {
                                    infoTarget = entry.file
                                }
                            },
                            onInfo = { infoTarget = entry.file },
                            onBookmark = { toggleBookmark(entry.file) }
                        )
                    }
                }
            }

            Text(
                (if (isHome) "$projectFileCount items in project library" else "$projectFileCount files in project  •  ${formatBytes(projectBytes)}") + if (isLoadingFiles) "  •  Updating…" else "",
                color = WorkspaceMuted, fontSize = 9.sp, modifier = Modifier.padding(bottom = 7.dp)
            )
        }
    }

    if (createDialog != null) {
        AlertDialog(
            onDismissRequest = { createDialog = null },
            title = { Text(if (createDialog == "folder") "Create folder" else "Create text file") },
            text = {
                OutlinedTextField(value = nameInput, onValueChange = { nameInput = it }, label = { Text("Name") }, singleLine = true)
            },
            confirmButton = {
                TextButton(onClick = {
                    val name = safeFileName(nameInput.trim())
                    if (name.isBlank() || name in setOf(".", "..")) statusMessage = "Enter a valid name"
                    else {
                        val target = File(currentDir, name)
                        if (target.exists()) statusMessage = "An item with that name already exists"
                        else {
                            val created = if (createDialog == "folder") target.mkdir() else target.createNewFile()
                            statusMessage = if (created) "Created $name" else "Could not create $name"
                            refresh()
                        }
                    }
                    createDialog = null
                }) { Text("Create", color = WorkspaceGreen) }
            },
            dismissButton = { TextButton(onClick = { createDialog = null }) { Text("Cancel") } },
            containerColor = WorkspaceSurface
        )
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename item") },
            text = { OutlinedTextField(value = nameInput.ifBlank { target.name }, onValueChange = { nameInput = it }, label = { Text("New name") }, singleLine = true) },
            confirmButton = {
                TextButton(onClick = {
                    val newName = safeFileName(nameInput.trim())
                    val destination = File(target.parentFile, newName)
                    statusMessage = when {
                        newName.isBlank() || newName in setOf(".", "..") -> "Invalid name"
                        destination.exists() -> "An item with that name already exists"
                        target.renameTo(destination) -> "Renamed to $newName"
                        else -> "Rename failed"
                    }
                    renameTarget = null; nameInput = ""; refresh()
                }) { Text("Rename", color = WorkspaceGreen) }
            },
            dismissButton = { TextButton(onClick = { renameTarget = null; nameInput = "" }) { Text("Cancel") } },
            containerColor = WorkspaceSurface
        )
    }

    if (deleteDialog) {
        AlertDialog(
            onDismissRequest = { deleteDialog = false },
            title = { Text("Delete ${selected.size} item(s)?") },
            text = { Text("This permanently removes the selected item(s) from this decoded workspace. Original APK files are not changed.") },
            confirmButton = {
                TextButton(onClick = {
                    val targets = selected.toList().map(::File)
                    deleteDialog = false
                    statusMessage = "Deleting ${targets.size} item(s)…"
                    scope.launch {
                        val failed = withContext(Dispatchers.IO) {
                            targets.filterNot { file ->
                                runCatching {
                                    file.canonicalPath.startsWith(root.canonicalPath + File.separator) && file.deleteRecursively()
                                }.getOrDefault(false)
                            }
                        }
                        statusMessage = if (failed.isEmpty()) "Deleted selected items" else "Could not delete ${failed.size} item(s)"
                        refresh()
                    }
                }) { Text("Delete", color = Color(0xFFFF8A80)) }
            },
            dismissButton = { TextButton(onClick = { deleteDialog = false }) { Text("Cancel") } },
            containerColor = WorkspaceSurface
        )
    }

    infoTarget?.let { file ->
        AlertDialog(
            onDismissRequest = { infoTarget = null },
            title = { Text(file.name, color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    InfoLine("Path", file.relativeTo(root).invariantSeparatorsPath)
                    InfoLine("Type", if (file.isDirectory) "Folder" else file.extension.uppercase(Locale.ROOT).ifBlank { "File" })
                    InfoLine("Size", if (file.isDirectory) "Folder" else formatBytes(file.length()))
                    InfoLine("Modified", java.text.DateFormat.getDateTimeInstance().format(java.util.Date(file.lastModified())))
                    InfoLine("Readable", file.canRead().toString())
                    InfoLine("Writable", file.canWrite().toString())
                }
            },
            confirmButton = { TextButton(onClick = { infoTarget = null }) { Text("Close", color = WorkspaceGreen) } },
            containerColor = WorkspaceSurface
        )
    }

    editorTarget?.let { file ->
        ProfessionalEditorScreen(
            initialFile = file,
            root = root,
            onClose = { editorTarget = null; refresh() },
            onSaved = { savedFile -> refresh(); statusMessage = "Saved ${savedFile.name}" }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun WorkspaceFileRow(
    entry: WorkspaceEntry,
    selected: Boolean,
    bookmarked: Boolean,
    onToggleSelect: () -> Unit,
    onOpen: () -> Unit,
    onInfo: () -> Unit,
    onBookmark: () -> Unit
) {
    val icon = when {
        entry.isDirectory -> Icons.Filled.Folder
        entry.file.extension.equals("xml", true) || entry.file.extension in setOf("smali", "java", "kt", "json", "dex") -> Icons.Filled.Code
        entry.file.extension.lowercase(Locale.ROOT) in imageExtensions -> Icons.Filled.Image
        entry.file.extension.lowercase(Locale.ROOT) in archiveExtensions -> Icons.Filled.Archive
        entry.file.extension.lowercase(Locale.ROOT) in textExtensions -> Icons.Filled.Description
        else -> Icons.Filled.InsertDriveFile
    }
    Card(
        colors = CardDefaults.cardColors(containerColor = if (selected) Color(0xFF26392D) else WorkspaceSurface),
        shape = RoundedCornerShape(13.dp)
    ) {
        Row(
            Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClick = onToggleSelect).padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = selected, onCheckedChange = { onToggleSelect() })
            Icon(icon, contentDescription = null, tint = if (entry.isDirectory) Color(0xFFE5C16D) else WorkspaceGreen, modifier = Modifier.size(24.dp))
            Column(Modifier.weight(1f).padding(start = 10.dp, end = 4.dp)) {
                Text(entry.file.name, color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                Text(
                    if (entry.isDirectory) "Folder  •  ${entry.file.list()?.size ?: 0} items" else "${entry.file.extension.uppercase(Locale.ROOT).ifBlank { "FILE" }}  •  ${formatBytes(entry.size)}",
                    color = WorkspaceMuted, fontSize = 10.sp, maxLines = 1
                )
            }
            if (bookmarked) Icon(Icons.Filled.Bookmark, contentDescription = "Bookmarked", tint = WorkspaceGreen, modifier = Modifier.size(15.dp))
            IconButton(onClick = onInfo, modifier = Modifier.size(34.dp)) { Icon(Icons.Filled.Info, contentDescription = "File info", tint = WorkspaceMuted, modifier = Modifier.size(18.dp)) }
            IconButton(onClick = onBookmark, modifier = Modifier.size(34.dp)) { Icon(if (bookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder, contentDescription = "Bookmark", tint = WorkspaceGreen, modifier = Modifier.size(18.dp)) }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TextEditorScreen(file: File, root: File, onClose: () -> Unit, onSaved: () -> Unit) {
    var content by remember(file.absolutePath) {
        mutableStateOf(runCatching { file.readText(Charsets.UTF_8) }.getOrDefault("Unable to read this file."))
    }
    var editorValue by remember(file.absolutePath) { mutableStateOf(TextFieldValue(content)) }
    var original by remember(file.absolutePath) { mutableStateOf(content) }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var showFind by remember { mutableStateOf(false) }
    var showReplace by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }
    var showDiscardDialog by remember { mutableStateOf(false) }
    val undo = remember { mutableStateListOf<String>() }
    val redo = remember { mutableStateListOf<String>() }
    val dirty = content != original
    val requestClose = { if (dirty) showDiscardDialog = true else onClose() }
    BackHandler(enabled = true) { requestClose() }

    if (file.length() > 2L * 1024L * 1024L) {
        AlertDialog(
            onDismissRequest = onClose,
            title = { Text("File too large for text editor") },
            text = { Text("This editor currently supports text files up to 2 MB. This file is ${formatBytes(file.length())}.") },
            confirmButton = { TextButton(onClick = onClose) { Text("Close") } },
            containerColor = WorkspaceSurface
        )
        return
    }

    Scaffold(
        containerColor = WorkspaceBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(file.name + if (dirty) " •" else "", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(file.relativeTo(root).invariantSeparatorsPath, color = WorkspaceMuted, fontSize = 10.sp, maxLines = 1)
                    }
                },
                navigationIcon = { IconButton(onClick = requestClose) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = WorkspaceGreen) } },
                actions = {
                    IconButton(onClick = { showFind = !showFind; showReplace = false }) { Icon(Icons.Filled.Search, contentDescription = "Find", tint = WorkspaceGreen) }
                    IconButton(onClick = { if (undo.isNotEmpty()) { redo.add(content); content = undo.removeAt(undo.lastIndex); editorValue = TextFieldValue(content) } }) { Icon(Icons.Filled.Undo, contentDescription = "Undo", tint = if (undo.isNotEmpty()) WorkspaceGreen else WorkspaceMuted) }
                    IconButton(onClick = { if (redo.isNotEmpty()) { undo.add(content); content = redo.removeAt(redo.lastIndex); editorValue = TextFieldValue(content) } }) { Icon(Icons.Filled.Redo, contentDescription = "Redo", tint = if (redo.isNotEmpty()) WorkspaceGreen else WorkspaceMuted) }
                    IconButton(onClick = {
                        runCatching {
                            val temp = File(file.parentFile, file.name + ".droidforge-tmp")
                            temp.writeText(content, Charsets.UTF_8)
                            if (file.exists() && !file.delete()) error("Could not replace original file")
                            if (!temp.renameTo(file)) { temp.copyTo(file, overwrite = true); temp.delete() }
                            original = content
                            message = "Saved successfully"
                            onSaved()
                        }.onFailure { message = "Save failed: ${it.message}" }
                    }) { Icon(Icons.Filled.Save, contentDescription = "Save", tint = if (dirty) WorkspaceGreen else WorkspaceMuted) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = WorkspaceBg)
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (showFind) {
                Card(colors = CardDefaults.cardColors(containerColor = WorkspaceSurface)) {
                    Column(Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                        OutlinedTextField(value = findText, onValueChange = { findText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Find text") })
                        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Button(onClick = {
                                if (findText.isNotEmpty()) {
                                    val index = content.indexOf(findText, ignoreCase = false)
                                    if (index >= 0) {
                                        editorValue = TextFieldValue(content, selection = TextRange(index, index + findText.length))
                                        message = "Match selected at character $index"
                                    } else message = "No match found"
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = WorkspaceGreen, contentColor = Color(0xFF062012))) { Text("Find first") }
                            OutlinedButton(onClick = { showReplace = !showReplace }) { Text("Replace") }
                            OutlinedButton(onClick = { showFind = false; showReplace = false }) { Text("Close") }
                        }
                        if (showReplace) {
                            OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Replace with") })
                            Button(onClick = {
                                if (findText.isNotEmpty()) {
                                    undo.add(content); redo.clear()
                                    val replacements = Regex(Regex.escape(findText)).findAll(content).count()
                                    val changed = content.replace(findText, replaceText)
                                    content = changed
                                    editorValue = TextFieldValue(changed)
                                    message = if (replacements == 0) "No matches replaced" else "Replaced $replacements occurrence(s)"
                                }
                            }, colors = ButtonDefaults.buttonColors(containerColor = WorkspaceGreen, contentColor = Color(0xFF062012))) { Text("Replace all") }
                        }
                    }
                }
            }
            if (message != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(message!!, color = WorkspaceGreen, fontSize = 11.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { message = null }) { Text("Dismiss", color = WorkspaceMuted) }
                }
            }
            Card(Modifier.weight(1f).fillMaxWidth(), colors = CardDefaults.cardColors(containerColor = Color(0xFF0C120E)), shape = RoundedCornerShape(12.dp)) {
                BasicTextField(
                    value = editorValue,
                    onValueChange = { next ->
                        if (next.text != content) {
                            undo.add(content)
                            if (undo.size > 100) undo.removeAt(0)
                            redo.clear()
                            content = next.text
                        }
                        editorValue = next
                    },
                    modifier = Modifier.fillMaxSize().padding(12.dp),
                    textStyle = TextStyle(color = Color(0xFFE0EDE4), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 18.sp),
                    cursorBrush = SolidColor(WorkspaceGreen),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                    decorationBox = { inner ->
                        Box {
                            if (content.isEmpty()) Text("Start editing…", color = WorkspaceMuted, fontFamily = FontFamily.Monospace)
                            inner()
                        }
                    }
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(file.extension.uppercase(Locale.ROOT).ifBlank { "TEXT" } + " • UTF-8", color = WorkspaceMuted, fontSize = 10.sp)
                Text("${content.lines().size} lines  •  ${content.length} chars", color = WorkspaceMuted, fontSize = 10.sp)
            }
            if (dirty) Text("Unsaved changes", color = Color(0xFFFFD180), fontSize = 10.sp)
        }
    }

    if (showDiscardDialog) {
        AlertDialog(
            onDismissRequest = { showDiscardDialog = false },
            title = { Text("Discard unsaved changes?") },
            text = { Text("Your edits to ${file.name} have not been saved.") },
            confirmButton = {
                TextButton(onClick = { showDiscardDialog = false; onClose() }) { Text("Discard", color = Color(0xFFFF8A80)) }
            },
            dismissButton = { TextButton(onClick = { showDiscardDialog = false }) { Text("Keep editing") } },
            containerColor = WorkspaceSurface
        )
    }
}

@Composable
private fun InfoLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, color = WorkspaceMuted, fontSize = 10.sp)
        Text(value, color = Color.White, fontSize = 12.sp)
    }
}

private fun isEditableText(file: File): Boolean =
    file.isFile && file.extension.lowercase(Locale.ROOT) in textExtensions && file.length() <= 1024L * 1024L

private fun safeFileName(value: String): String = value.replace('/', '_').replace('\\', '_').trim()

private fun uniqueDestination(parent: File, name: String): File {
    var candidate = File(parent, name)
    if (!candidate.exists()) return candidate
    val base = name.substringBeforeLast('.', name)
    val extension = name.substringAfterLast('.', "").takeIf { it.isNotEmpty() }
    var index = 1
    do {
        val nextName = if (extension == null) "$base ($index)" else "$base ($index).$extension"
        candidate = File(parent, nextName)
        index++
    } while (candidate.exists() && index < 10_000)
    return candidate
}

private fun queryDisplayName(context: Context, uri: Uri): String? =
    context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
        if (cursor.moveToFirst()) cursor.getString(0) else null
    }

private fun loadBookmarks(context: Context, root: File): Set<String> =
    context.getSharedPreferences("droidforge_workspace", Context.MODE_PRIVATE)
        .getStringSet("bookmarks:${root.absolutePath}", emptySet())?.filter { it.startsWith(root.absolutePath) }?.toSet().orEmpty()

private fun saveBookmarks(context: Context, root: File, values: Set<String>) {
    context.getSharedPreferences("droidforge_workspace", Context.MODE_PRIVATE).edit()
        .putStringSet("bookmarks:${root.absolutePath}", values).apply()
}

private fun addRecent(context: Context, root: File, file: File) {
    val prefs = context.getSharedPreferences("droidforge_workspace", Context.MODE_PRIVATE)
    val key = "recent:${root.absolutePath}"
    val existing = prefs.getStringSet(key, emptySet()).orEmpty().toMutableList()
    existing.remove(file.absolutePath)
    existing.add(0, file.absolutePath)
    prefs.edit().putStringSet(key, existing.take(30).toSet()).apply()
}

private fun loadRecent(context: Context, root: File): List<String> =
    context.getSharedPreferences("droidforge_workspace", Context.MODE_PRIVATE)
        .getStringSet("recent:${root.absolutePath}", emptySet()).orEmpty().toList()
        .sortedByDescending { path -> File(path).lastModified() }

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
