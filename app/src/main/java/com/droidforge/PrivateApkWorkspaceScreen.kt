package com.droidforge

import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Apps
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import java.util.Properties

private val PrivateGreen = Color(0xFF69E59A)
private val PrivateBackground = Color(0xFF101512)
private val PrivateSurface = Color(0xFF1B241F)
private val PrivateMuted = Color(0xFFB2C0B7)

private data class PrivateApkProject(
    val directory: File,
    val appName: String,
    val packageName: String,
    val versionName: String,
    val fileCount: Int,
    val totalBytes: Long,
    val modified: Long
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivateApkWorkspaceScreen(
    root: File,
    refreshKey: Int,
    isDecoding: Boolean,
    decodeError: String?,
    onOpenApk: () -> Unit,
    onOpenInstalledApps: () -> Unit,
    onOpenProject: (File, String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var projects by remember { mutableStateOf<List<PrivateApkProject>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var pendingDelete by remember { mutableStateOf<PrivateApkProject?>(null) }
    var deleteMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(root.absolutePath, refreshKey) {
        isLoading = true
        projects = withContext(Dispatchers.IO) { loadPrivateApkProjects(root) }
        isLoading = false
    }

    Scaffold(
        containerColor = PrivateBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(
                            "DroidForge",
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            fontSize = 20.sp,
                            maxLines = 1
                        )
                        Text(
                            "PRIVATE APK WORKSPACE",
                            color = PrivateMuted,
                            fontSize = 9.sp,
                            letterSpacing = 1.7.sp,
                            maxLines = 1
                        )
                    }
                },
                navigationIcon = {
                    Image(
                        painter = painterResource(id = R.drawable.droidforge_launcher),
                        contentDescription = "DroidForge",
                        modifier = Modifier.padding(horizontal = 13.dp).size(32.dp)
                    )
                },
                actions = {
                    IconButton(onClick = {
                        scope.launch {
                            isLoading = true
                            projects = withContext(Dispatchers.IO) { loadPrivateApkProjects(root) }
                            isLoading = false
                        }
                    }) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh projects", tint = PrivateGreen)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = PrivateBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = Color(0xFF1D2A22)),
                shape = RoundedCornerShape(20.dp)
            ) {
                Column(
                    Modifier.fillMaxWidth().padding(18.dp),
                    verticalArrangement = Arrangement.spacedBy(11.dp)
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Lock, contentDescription = null, tint = PrivateGreen, modifier = Modifier.size(20.dp))
                        Text(
                            "  YOUR PRIVATE APK SPACE",
                            color = PrivateGreen,
                            fontWeight = FontWeight.Bold,
                            fontSize = 10.sp,
                            letterSpacing = 1.25.sp
                        )
                    }
                    Text(
                        "Your APKs. Your workspace.",
                        color = Color.White,
                        fontSize = 21.sp,
                        lineHeight = 25.sp,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "APKs you open or extract are copied into DroidForge's private app storage. Your decoded projects stay here, separate from general phone storage.",
                        color = PrivateMuted,
                        fontSize = 12.sp,
                        lineHeight = 18.sp
                    )
                    Button(
                        onClick = onOpenApk,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = PrivateGreen,
                            contentColor = Color(0xFF062012)
                        ),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Icon(Icons.Filled.Archive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Text("  Open APK", fontWeight = FontWeight.Bold)
                    }
                    OutlinedButton(
                        onClick = onOpenInstalledApps,
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(28.dp)
                    ) {
                        Icon(Icons.Filled.Apps, contentDescription = null, tint = PrivateGreen, modifier = Modifier.size(18.dp))
                        Text("  Extract from installed apps", color = PrivateGreen, fontWeight = FontWeight.SemiBold)
                    }
                }
            }

            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text("PRIVATE PROJECTS", color = PrivateGreen, fontWeight = FontWeight.Bold, fontSize = 11.sp, letterSpacing = 1.2.sp)
                    Text("${projects.size} saved APK project(s)", color = PrivateMuted, fontSize = 10.sp)
                }
                if (isLoading) CircularProgressIndicator(color = PrivateGreen, modifier = Modifier.size(19.dp), strokeWidth = 2.dp)
            }

            decodeError?.let {
                Card(colors = CardDefaults.cardColors(containerColor = Color(0xFF382522))) {
                    Text(
                        it,
                        color = Color(0xFFFFB4AB),
                        fontSize = 11.sp,
                        modifier = Modifier.fillMaxWidth().padding(12.dp)
                    )
                }
            }

            deleteMessage?.let {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(it, color = PrivateMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { deleteMessage = null }) { Text("Dismiss", color = PrivateGreen) }
                }
            }

            when {
                isDecoding -> Box(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = PrivateGreen)
                        Text("Decoding APK into private storage…", color = PrivateMuted, fontSize = 12.sp)
                    }
                }

                isLoading && projects.isEmpty() -> Box(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) { CircularProgressIndicator(color = PrivateGreen) }

                projects.isEmpty() -> Box(
                    Modifier.fillMaxWidth().weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(9.dp)) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = PrivateMuted, modifier = Modifier.size(48.dp))
                        Text("Your private APK space is empty", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 16.sp)
                        Text(
                            "Open an APK or extract an installed app to create your first editable project.",
                            color = PrivateMuted,
                            fontSize = 11.sp,
                            lineHeight = 17.sp
                        )
                    }
                }

                else -> LazyColumn(
                    Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(projects, key = { it.directory.absolutePath }) { project ->
                        PrivateProjectCard(
                            project = project,
                            onOpen = { onOpenProject(project.directory, project.appName) },
                            onDelete = { pendingDelete = project }
                        )
                    }
                }
            }

            Text(
                "Private app storage  •  ${root.absolutePath}",
                color = PrivateMuted,
                fontSize = 9.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(bottom = 5.dp)
            )
        }
    }

    pendingDelete?.let { project ->
        AlertDialog(
            onDismissRequest = { pendingDelete = null },
            title = { Text("Delete private project?") },
            text = { Text("This permanently deletes ${project.appName} and its private decoded files. It does not uninstall the original app.") },
            confirmButton = {
                TextButton(onClick = {
                    pendingDelete = null
                    scope.launch {
                        val deleted = withContext(Dispatchers.IO) {
                            val rootPath = root.canonicalFile.path + File.separator
                            project.directory.canonicalFile.path.startsWith(rootPath) &&
                                project.directory.deleteRecursively()
                        }
                        projects = withContext(Dispatchers.IO) { loadPrivateApkProjects(root) }
                        deleteMessage = if (deleted) "Deleted ${project.appName}" else "Could not delete this project"
                    }
                }) { Text("Delete", color = Color(0xFFFF8A80)) }
            },
            dismissButton = {
                TextButton(onClick = { pendingDelete = null }) { Text("Cancel", color = PrivateGreen) }
            },
            containerColor = PrivateSurface
        )
    }
}

@Composable
private fun PrivateProjectCard(
    project: PrivateApkProject,
    onOpen: () -> Unit,
    onDelete: () -> Unit
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onOpen),
        colors = CardDefaults.cardColors(containerColor = PrivateSurface),
        shape = RoundedCornerShape(15.dp)
    ) {
        Column(Modifier.fillMaxWidth().padding(13.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Filled.Android, contentDescription = null, tint = PrivateGreen, modifier = Modifier.size(27.dp))
                Column(Modifier.weight(1f).padding(start = 10.dp)) {
                    Text(project.appName, color = Color.White, fontWeight = FontWeight.SemiBold, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(project.packageName, color = PrivateMuted, fontSize = 9.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                IconButton(onClick = onDelete) {
                    Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete project", tint = PrivateMuted)
                }
            }
            Text(
                "Version ${project.versionName}  •  ${project.fileCount} files  •  ${formatPrivateBytes(project.totalBytes)}",
                color = PrivateMuted,
                fontSize = 10.sp,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Modified ${java.text.DateFormat.getDateTimeInstance().format(java.util.Date(project.modified))}",
                    color = PrivateMuted,
                    fontSize = 9.sp,
                    modifier = Modifier.weight(1f)
                )
                Text("OPEN PROJECT  ›", color = PrivateGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp)
            }
        }
    }
}

private fun loadPrivateApkProjects(root: File): List<PrivateApkProject> {
    if (!root.exists()) root.mkdirs()
    return root.listFiles().orEmpty()
        .asSequence()
        .filter { it.isDirectory && !it.name.startsWith(".") }
        .map { directory ->
            val properties = Properties()
            val metadata = File(directory, ".droidforge-original/project.properties")
            runCatching { metadata.inputStream().buffered().use { input -> properties.load(input) } }
            var count = 0
            var bytes = 0L
            directory.walkTopDown().maxDepth(32)
                .onEnter { dir -> dir == directory || !dir.name.startsWith(".droidforge-") }
                .forEach { file ->
                    if (file.isFile && !file.relativeTo(directory).path.split(File.separator).any { it.startsWith(".droidforge-") }) {
                        count++
                        bytes += file.length()
                    }
                }
            PrivateApkProject(
                directory = directory,
                appName = properties.getProperty("appName")?.takeIf { it.isNotBlank() }
                    ?: directory.name.substringBeforeLast('-').replace('_', ' '),
                packageName = properties.getProperty("packageName") ?: "Package information unavailable",
                versionName = properties.getProperty("versionName") ?: "Unknown",
                fileCount = count,
                totalBytes = bytes,
                modified = directory.lastModified()
            )
        }
        .sortedByDescending { it.modified }
        .toList()
}

private fun formatPrivateBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
