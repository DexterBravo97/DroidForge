package com.droidforge

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.platform.LocalContext
import androidx.documentfile.provider.DocumentFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.Locale

private val DeviceGreen = Color(0xFF69E59A)
private val DeviceBg = Color(0xFF101512)
private val DeviceSurface = Color(0xFF1B241F)
private val DeviceMuted = Color(0xFFB2C0B7)

private enum class DeviceFilter(val label: String) {
    ALL("All"), APK("APK"), TEXT("Text"), XML("XML"), SMALI("Smali"), IMAGES("Images"), ARCHIVES("Archives")
}

private enum class DeviceSort(val label: String) {
    NAME("Name"), SIZE("Size"), MODIFIED("Modified")
}

private data class DeviceEntry(
    val document: DocumentFile,
    val name: String,
    val isDirectory: Boolean,
    val size: Long,
    val modified: Long,
    val mimeType: String?
) {
    val extension: String get() = name.substringAfterLast('.', "").lowercase(Locale.ROOT)
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DeviceStorageScreen(
    treeUri: Uri,
    onBack: () -> Unit,
    onChangeLocation: () -> Unit,
    onOpenApk: (Uri) -> Unit,
    onImportFile: (Uri, String) -> Unit
) {
    val context = LocalContext.current
    val rootDocument = remember(treeUri) { DocumentFile.fromTreeUri(context, treeUri) }
    val folderStack = remember(treeUri) {
        mutableStateListOf<DocumentFile>().apply { rootDocument?.let { add(it) } }
    }
    val currentFolder = folderStack.lastOrNull()
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(DeviceFilter.ALL) }
    var sort by remember { mutableStateOf(DeviceSort.NAME) }
    var sortMenu by remember { mutableStateOf(false) }
    var refreshToken by remember { mutableStateOf(0) }
    var isLoading by remember { mutableStateOf(true) }
    var entries by remember { mutableStateOf<List<DeviceEntry>>(emptyList()) }
    var selectedInfo by remember { mutableStateOf<DeviceEntry?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    BackHandler(enabled = true) {
        if (selectedInfo != null) selectedInfo = null
        else if (folderStack.size > 1) folderStack.removeAt(folderStack.lastIndex)
        else onBack()
    }

    LaunchedEffect(treeUri, currentFolder?.uri, query, filter, sort, refreshToken) {
        isLoading = true
        errorMessage = null
        val folder = currentFolder
        val q = query.trim()
        val selectedFilter = filter
        val selectedSort = sort
        val result = runCatching {
            withContext(Dispatchers.IO) {
                requireNotNull(folder) { "The selected storage folder is no longer available." }
                folder.listFiles().asSequence()
                    .mapNotNull { document ->
                        val name = document.name ?: return@mapNotNull null
                        DeviceEntry(
                            document = document,
                            name = name,
                            isDirectory = document.isDirectory,
                            size = document.length(),
                            modified = document.lastModified(),
                            mimeType = document.type
                        )
                    }
                    .filter { entry ->
                        val nameMatches = q.isBlank() || entry.name.contains(q, ignoreCase = true)
                        val typeMatches = entry.isDirectory || when (selectedFilter) {
                            DeviceFilter.ALL -> true
                            DeviceFilter.APK -> entry.extension == "apk"
                            DeviceFilter.TEXT -> entry.extension in setOf("txt", "json", "yaml", "yml", "properties", "html", "js", "kt", "java", "md", "css", "csv", "xml", "smali")
                            DeviceFilter.XML -> entry.extension == "xml"
                            DeviceFilter.SMALI -> entry.extension == "smali"
                            DeviceFilter.IMAGES -> entry.extension in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg")
                            DeviceFilter.ARCHIVES -> entry.extension in setOf("zip", "apk", "jar", "aar", "7z", "rar", "tar", "gz")
                        }
                        nameMatches && typeMatches
                    }
                    .sortedWith(
                        when (selectedSort) {
                            DeviceSort.NAME -> compareBy<DeviceEntry> { !it.isDirectory }.thenBy { it.name.lowercase(Locale.ROOT) }
                            DeviceSort.SIZE -> compareBy<DeviceEntry> { !it.isDirectory }.thenByDescending { it.size }
                            DeviceSort.MODIFIED -> compareBy<DeviceEntry> { !it.isDirectory }.thenByDescending { it.modified }
                        }
                    )
                    .take(3000)
                    .toList()
            }
        }
        result.onSuccess { entries = it }
            .onFailure { errorMessage = it.message ?: "Could not read this storage location."; entries = emptyList() }
        isLoading = false
    }

    Scaffold(
        containerColor = DeviceBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("Device storage", color = Color.White, fontSize = 18.sp)
                        Text("BROWSE ACCESSIBLE FOLDERS", color = DeviceMuted, fontSize = 9.sp, letterSpacing = 1.1.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = {
                        if (folderStack.size > 1) folderStack.removeAt(folderStack.lastIndex) else onBack()
                    }) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = DeviceGreen) }
                },
                actions = {
                    IconButton(onClick = { refreshToken++ }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = DeviceGreen)
                    }
                    IconButton(onClick = onChangeLocation) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Choose another folder", tint = DeviceGreen)
                    }
                    IconButton(onClick = { sortMenu = true }) {
                        Icon(Icons.Filled.Sort, contentDescription = "Sort", tint = DeviceGreen)
                    }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        DeviceSort.values().forEach { option ->
                            DropdownMenuItem(
                                text = { Text("Sort by ${option.label}") },
                                onClick = { sort = option; sortMenu = false }
                            )
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DeviceBg)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(9.dp)
        ) {
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                folderStack.forEachIndexed { index, folder ->
                    TextButton(onClick = { while (folderStack.size > index + 1) folderStack.removeAt(folderStack.lastIndex) }) {
                        Text(folder.name ?: if (index == 0) "Storage" else "Folder", color = DeviceGreen, maxLines = 1)
                    }
                    if (index < folderStack.lastIndex) Text("/", color = DeviceMuted)
                }
            }

            Card(colors = CardDefaults.cardColors(containerColor = DeviceSurface), shape = RoundedCornerShape(13.dp)) {
                Row(Modifier.fillMaxWidth().padding(11.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.Info, contentDescription = null, tint = DeviceGreen, modifier = Modifier.size(19.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(
                        "Browse folders granted by Android. Some protected system locations may be unavailable.",
                        color = DeviceMuted, fontSize = 10.sp, lineHeight = 14.sp
                    )
                }
            }

            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search this folder…", color = DeviceMuted) },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DeviceGreen) },
                colors = androidx.compose.material3.OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = DeviceGreen,
                    unfocusedBorderColor = Color(0xFF35443A),
                    focusedTextColor = Color.White,
                    unfocusedTextColor = Color.White,
                    cursorColor = DeviceGreen
                )
            )

            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                DeviceFilter.values().forEach { option ->
                    FilterChip(
                        selected = filter == option,
                        onClick = { filter = option },
                        label = { Text(option.label) }
                    )
                }
            }

            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text("${entries.size} items", color = DeviceMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                TextButton(onClick = onChangeLocation) { Text("Change location", color = DeviceGreen, fontSize = 11.sp) }
            }

            when {
                isLoading && entries.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = DeviceGreen)
                        Text("Reading folder…", color = DeviceMuted, fontSize = 12.sp)
                    }
                }
                errorMessage != null -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(errorMessage!!, color = Color(0xFFFFB4AB), fontSize = 12.sp)
                        OutlinedButton(onClick = onChangeLocation) { Text("Choose folder again") }
                    }
                }
                entries.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = DeviceMuted, modifier = Modifier.size(42.dp))
                        Text("This folder is empty", color = Color.White)
                        Text("Try another folder or clear the filter.", color = DeviceMuted, fontSize = 11.sp)
                    }
                }
                else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    items(entries, key = { it.document.uri.toString() }) { entry ->
                        DeviceStorageRow(
                            entry = entry,
                            onOpen = {
                                when {
                                    entry.isDirectory -> folderStack.add(entry.document)
                                    entry.extension == "apk" -> onOpenApk(entry.document.uri)
                                    else -> selectedInfo = entry
                                }
                            },
                            onInfo = { selectedInfo = entry }
                        )
                    }
                }
            }
        }
    }

    selectedInfo?.let { entry ->
        AlertDialog(
            onDismissRequest = { selectedInfo = null },
            title = { Text(entry.name, color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (entry.isDirectory) "Folder" else entry.mimeType ?: entry.extension.uppercase(Locale.ROOT).ifBlank { "File" }, color = DeviceMuted, fontSize = 12.sp)
                    if (!entry.isDirectory) Text("Size: ${formatDeviceBytes(entry.size)}", color = DeviceMuted, fontSize = 12.sp)
                    Text("Modified: ${if (entry.modified > 0) java.text.DateFormat.getDateTimeInstance().format(java.util.Date(entry.modified)) else "Unknown"}", color = DeviceMuted, fontSize = 12.sp)
                    Text("Location: ${folderStack.mapNotNull { it.name }.joinToString("/")}/${entry.name}", color = DeviceMuted, fontSize = 10.sp)
                }
            },
            confirmButton = {
                if (!entry.isDirectory) {
                    TextButton(onClick = {
                        onImportFile(entry.document.uri, entry.name)
                        selectedInfo = null
                    }) { Text("Import to workspace", color = DeviceGreen) }
                }
            },
            dismissButton = { TextButton(onClick = { selectedInfo = null }) { Text("Close", color = DeviceMuted) } },
            containerColor = DeviceSurface
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun DeviceStorageRow(entry: DeviceEntry, onOpen: () -> Unit, onInfo: () -> Unit) {
    val icon = when {
        entry.isDirectory -> Icons.Filled.Folder
        entry.extension == "apk" -> Icons.Filled.Android
        entry.extension in setOf("zip", "jar", "aar", "7z", "rar", "tar", "gz") -> Icons.Filled.Archive
        entry.extension in setOf("png", "jpg", "jpeg", "webp", "gif", "bmp", "svg") -> Icons.Filled.Image
        entry.extension in setOf("xml", "smali", "json", "txt", "java", "kt") -> Icons.Filled.Description
        else -> Icons.Filled.InsertDriveFile
    }
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClick = onInfo),
        colors = CardDefaults.cardColors(containerColor = DeviceSurface),
        shape = RoundedCornerShape(11.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 11.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (entry.isDirectory || entry.extension == "apk") DeviceGreen else DeviceMuted, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(entry.name, color = Color.White, fontSize = 13.sp, maxLines = 1)
                Text(
                    if (entry.isDirectory) "Folder" else "${entry.extension.uppercase(Locale.ROOT).ifBlank { "FILE" }} • ${formatDeviceBytes(entry.size)}",
                    color = DeviceMuted, fontSize = 10.sp
                )
            }
            if (entry.extension == "apk" && !entry.isDirectory) Text("OPEN", color = DeviceGreen, fontSize = 9.sp)
            IconButton(onClick = onInfo) { Icon(Icons.Filled.Info, contentDescription = "File information", tint = DeviceMuted) }
        }
    }
}

private fun formatDeviceBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
