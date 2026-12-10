package com.droidforge

import android.Manifest
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.Settings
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Sort
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import android.content.pm.PackageManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val FileGreen = Color(0xFF69E59A)
private val FileBackground = Color(0xFF101512)
private val FileSurface = Color(0xFF1B241F)
private val FileMuted = Color(0xFFB2C0B7)

private enum class BrowserFilter(val label: String) {
    ALL("All"), APK("APK"), DEX("DEX"), XML("XML"), SMALI("Smali"), TEXT("Text"), ARCHIVES("Archives")
}
private enum class BrowserSort(val label: String) { NAME("Name"), SIZE("Size"), MODIFIED("Modified") }
private data class BrowserEntry(val file: File) {
    val name: String get() = file.name
    val directory: Boolean get() = file.isDirectory
    val extension: String get() = file.extension.lowercase(Locale.ROOT)
    val size: Long get() = if (directory) 0L else file.length()
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalFoundationApi::class)
@Composable
fun DeviceFileManagerScreen(
    onOpenApk: (File) -> Unit,
    onOpenEditor: (File) -> Unit,
    onOpenInstalledApps: () -> Unit,
    onOpenProjects: () -> Unit
) {
    val context = LocalContext.current
    val root = remember { Environment.getExternalStorageDirectory() }
    val scope = rememberCoroutineScope()
    var hasAccess by remember { mutableStateOf(hasSharedStorageAccess(context)) }
    var currentDirectory by remember { mutableStateOf(root) }
    var query by remember { mutableStateOf("") }
    var filter by remember { mutableStateOf(BrowserFilter.ALL) }
    var sort by remember { mutableStateOf(BrowserSort.NAME) }
    var sortMenu by remember { mutableStateOf(false) }
    var entries by remember { mutableStateOf<List<BrowserEntry>>(emptyList()) }
    var isLoading by remember { mutableStateOf(false) }
    var refreshKey by remember { mutableStateOf(0) }
    var infoFile by remember { mutableStateOf<File?>(null) }
    var createFolderDialog by remember { mutableStateOf(false) }
    var folderName by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) {
        hasAccess = hasSharedStorageAccess(context)
        refreshKey++
    }
    val settingsLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.StartActivityForResult()
    ) {
        hasAccess = hasSharedStorageAccess(context)
        refreshKey++
    }

    fun requestStorageAccess() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val intent = Intent(
                Settings.ACTION_MANAGE_APP_ALL_FILES_ACCESS_PERMISSION,
                Uri.parse("package:${context.packageName}")
            )
            runCatching { settingsLauncher.launch(intent) }.onFailure {
                settingsLauncher.launch(Intent(Settings.ACTION_MANAGE_ALL_FILES_ACCESS_PERMISSION))
            }
        } else {
            permissionLauncher.launch(
                arrayOf(Manifest.permission.READ_EXTERNAL_STORAGE, Manifest.permission.WRITE_EXTERNAL_STORAGE)
            )
        }
    }

    LaunchedEffect(currentDirectory.absolutePath, query, filter, sort, hasAccess, refreshKey) {
        if (!hasAccess) {
            entries = emptyList()
            return@LaunchedEffect
        }
        isLoading = true
        entries = withContext(Dispatchers.IO) {
            val children = currentDirectory.listFiles()?.asSequence().orEmpty()
                .filter { it.exists() }
                .filter { query.isBlank() || it.name.contains(query, ignoreCase = true) }
                .filter { file ->
                    if (file.isDirectory || filter == BrowserFilter.ALL) true
                    else when (filter) {
                        BrowserFilter.APK -> file.extension.equals("apk", true)
                        BrowserFilter.DEX -> file.extension.equals("dex", true)
                        BrowserFilter.XML -> file.extension.equals("xml", true)
                        BrowserFilter.SMALI -> file.extension.equals("smali", true)
                        BrowserFilter.TEXT -> file.extension.lowercase(Locale.ROOT) in setOf("txt", "json", "properties", "yml", "yaml", "java", "kt", "md", "html", "css", "gradle", "kts")
                        BrowserFilter.ARCHIVES -> file.extension.lowercase(Locale.ROOT) in setOf("zip", "jar", "aar", "7z", "rar", "tar", "gz")
                        BrowserFilter.ALL -> true
                    }
                }
                .toList()
            val directories = children.filter { it.isDirectory }.sortedBy { it.name.lowercase(Locale.ROOT) }
            val files = children.filter { it.isFile }.let { list ->
                when (sort) {
                    BrowserSort.NAME -> list.sortedBy { it.name.lowercase(Locale.ROOT) }
                    BrowserSort.SIZE -> list.sortedByDescending { it.length() }
                    BrowserSort.MODIFIED -> list.sortedByDescending { it.lastModified() }
                }
            }
            (directories + files).take(5000).map(::BrowserEntry)
        }
        isLoading = false
    }

    BackHandler(enabled = currentDirectory.absolutePath != root.absolutePath) {
        currentDirectory.parentFile?.let { parent ->
            if (parent.absolutePath.startsWith(root.absolutePath)) currentDirectory = parent
            else currentDirectory = root
        } ?: run { currentDirectory = root }
    }

    Scaffold(
        containerColor = FileBackground,
        topBar = {
            TopAppBar(
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(9.dp)) {
                        Icon(Icons.Filled.Android, contentDescription = null, tint = FileGreen, modifier = Modifier.size(27.dp))
                        Column(verticalArrangement = Arrangement.spacedBy(0.dp)) {
                            Text("DroidForge", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                            Text("DEVICE FILE MANAGER", color = FileMuted, fontSize = 9.sp, letterSpacing = 1.7.sp, maxLines = 1)
                        }
                    }
                },
                actions = {
                    IconButton(onClick = onOpenInstalledApps) { Icon(Icons.Filled.Apps, contentDescription = "Installed applications", tint = FileGreen) }
                    IconButton(onClick = onOpenProjects) { Icon(Icons.Filled.FolderOpen, contentDescription = "APK projects", tint = FileGreen) }
                    IconButton(onClick = { refreshKey++ }) { Icon(Icons.Filled.Refresh, contentDescription = "Refresh", tint = FileGreen) }
                    IconButton(onClick = { sortMenu = true }) { Icon(Icons.Filled.Sort, contentDescription = "Sort", tint = FileGreen) }
                    DropdownMenu(expanded = sortMenu, onDismissRequest = { sortMenu = false }) {
                        BrowserSort.values().forEach { option ->
                            DropdownMenuItem(text = { Text("Sort by ${option.label}") }, onClick = { sort = option; sortMenu = false })
                        }
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = FileBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = {
                    if (currentDirectory.absolutePath != root.absolutePath) currentDirectory.parentFile?.let { currentDirectory = it }
                }, enabled = currentDirectory.absolutePath != root.absolutePath) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Parent folder", tint = if (currentDirectory.absolutePath != root.absolutePath) FileGreen else FileMuted)
                }
                Column(Modifier.weight(1f)) {
                    Text(if (currentDirectory.absolutePath == root.absolutePath) "Internal storage" else currentDirectory.name, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                    Text(currentDirectory.absolutePath.removePrefix(root.absolutePath).ifBlank { "/" }, color = FileGreen, fontSize = 10.sp, maxLines = 1)
                }
                Text("${entries.size} items", color = FileMuted, fontSize = 10.sp)
            }

            if (!hasAccess) {
                Card(colors = CardDefaults.cardColors(containerColor = FileSurface), shape = RoundedCornerShape(18.dp)) {
                    Column(Modifier.fillMaxWidth().padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Icon(Icons.Filled.Storage, contentDescription = null, tint = FileGreen, modifier = Modifier.size(32.dp))
                        Text("Allow DroidForge to browse shared storage", color = Color.White, fontWeight = FontWeight.Bold)
                        Text(
                            "This enables manual folder navigation and direct APK selection. Android will ask you to grant the special all-files access permission in Settings.",
                            color = FileMuted,
                            fontSize = 12.sp
                        )
                        Button(onClick = { requestStorageAccess() }, modifier = Modifier.fillMaxWidth()) {
                            Text("Grant storage access")
                        }
                    }
                }
                Text("You can still open a single APK using the system picker from the Projects screen.", color = FileMuted, fontSize = 11.sp)
            } else {
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search this folder…") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = FileGreen) }
                )
                Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    BrowserFilter.values().forEach { option ->
                        FilterChip(selected = filter == option, onClick = { filter = option }, label = { Text(option.label) })
                    }
                }
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text("Browse folders manually · APK files open in Decoder", color = FileMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { folderName = ""; createFolderDialog = true }) { Text("New folder", color = FileGreen, fontSize = 11.sp) }
                }
                when {
                    isLoading -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = FileGreen)
                    }
                    entries.isEmpty() -> Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = FileMuted, modifier = Modifier.size(48.dp))
                            Text("No files in this folder", color = Color.White, fontWeight = FontWeight.Bold)
                            Text("Change the filter or open another folder.", color = FileMuted, fontSize = 11.sp)
                        }
                    }
                    else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        items(entries, key = { it.file.absolutePath }) { entry ->
                            FileManagerRow(
                                entry = entry,
                                onOpen = {
                                    if (entry.directory) currentDirectory = entry.file
                                    else when {
                                        entry.extension == "apk" -> onOpenApk(entry.file)
                                        entry.extension in setOf("xml", "smali", "txt", "json", "properties", "yml", "yaml", "java", "kt", "md", "html", "css", "gradle", "kts", "pro", "cfg", "ini") -> onOpenEditor(entry.file)
                                        else -> infoFile = entry.file
                                    }
                                },
                                onInfo = { infoFile = entry.file }
                            )
                        }
                    }
                }
            }
            status?.let { Text(it, color = FileGreen, fontSize = 10.sp) }
            Text("Sheheran Nazar · Sri Lankan Android Developer", color = FileMuted, fontSize = 9.sp, maxLines = 1)
        }
    }

    if (createFolderDialog) {
        AlertDialog(
            onDismissRequest = { createFolderDialog = false },
            title = { Text("Create folder") },
            text = {
                OutlinedTextField(value = folderName, onValueChange = { folderName = it.take(80) }, singleLine = true, label = { Text("Folder name") })
            },
            confirmButton = {
                TextButton(onClick = {
                    val safeName = folderName.trim()
                    if (safeName.isNotBlank() && !safeName.contains('/') && !safeName.contains('\\')) {
                        val created = File(currentDirectory, safeName).mkdir()
                        status = if (created) "Folder created" else "Could not create folder"
                        refreshKey++
                    }
                    createFolderDialog = false
                }) { Text("Create", color = FileGreen) }
            },
            dismissButton = { TextButton(onClick = { createFolderDialog = false }) { Text("Cancel") } },
            containerColor = FileSurface
        )
    }

    infoFile?.let { file ->
        AlertDialog(
            onDismissRequest = { infoFile = null },
            title = { Text(file.name) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(if (file.isDirectory) "Folder" else "${file.extension.uppercase(Locale.ROOT)} file", color = FileMuted)
                    if (file.isFile) Text("Size: ${formatBrowserBytes(file.length())}", color = FileMuted)
                    Text("Modified: ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(file.lastModified()))}", color = FileMuted)
                    Text(file.absolutePath, color = FileMuted, fontSize = 10.sp)
                }
            },
            confirmButton = {
                if (file.isFile && file.extension.equals("apk", true)) {
                    TextButton(onClick = { infoFile = null; onOpenApk(file) }) { Text("Decode APK", color = FileGreen) }
                } else TextButton(onClick = { infoFile = null }) { Text("Close", color = FileGreen) }
            },
            dismissButton = { TextButton(onClick = { infoFile = null }) { Text("Dismiss") } },
            containerColor = FileSurface
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun FileManagerRow(entry: BrowserEntry, onOpen: () -> Unit, onInfo: () -> Unit) {
    val icon = when {
        entry.directory -> Icons.Filled.Folder
        entry.extension == "apk" -> Icons.Filled.Android
        entry.extension == "dex" -> Icons.Filled.Code
        entry.extension in setOf("zip", "jar", "aar", "7z", "rar", "tar", "gz") -> Icons.Filled.Archive
        entry.extension in setOf("xml", "smali", "txt", "json", "java", "kt", "md", "properties") -> Icons.Filled.Description
        else -> Icons.Filled.InsertDriveFile
    }
    Card(
        modifier = Modifier.fillMaxWidth().combinedClickable(onClick = onOpen, onLongClick = onInfo),
        colors = CardDefaults.cardColors(containerColor = FileSurface),
        shape = RoundedCornerShape(12.dp)
    ) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
            Icon(icon, contentDescription = null, tint = if (entry.directory || entry.extension == "apk") FileGreen else FileMuted, modifier = Modifier.size(25.dp))
            Spacer(Modifier.width(11.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(entry.name, color = Color.White, fontSize = 13.sp, maxLines = 1)
                Text(
                    if (entry.directory) "Folder" else "${entry.extension.uppercase(Locale.ROOT).ifBlank { "FILE" }} • ${formatBrowserBytes(entry.size)}",
                    color = FileMuted,
                    fontSize = 10.sp
                )
            }
            if (entry.extension == "apk" && !entry.directory) Text("OPEN", color = FileGreen, fontSize = 9.sp, fontWeight = FontWeight.Bold)
            IconButton(onClick = onInfo) { Icon(Icons.Filled.Info, contentDescription = "File details", tint = FileMuted) }
        }
    }
}

private fun hasSharedStorageAccess(context: Context): Boolean = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
    Environment.isExternalStorageManager()
} else {
    ContextCompat.checkSelfPermission(context, Manifest.permission.READ_EXTERNAL_STORAGE) == PackageManager.PERMISSION_GRANTED
}

private fun formatBrowserBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L * 1024L -> String.format(Locale.ROOT, "%.2f GB", bytes / (1024.0 * 1024.0 * 1024.0))
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
