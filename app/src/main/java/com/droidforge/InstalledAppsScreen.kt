package com.droidforge

import android.content.Context
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import android.graphics.Bitmap
import androidx.core.graphics.drawable.toBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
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
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val AppsGreen = Color(0xFF69E59A)
private val AppsBackground = Color(0xFF101512)
private val AppsSurface = Color(0xFF1B241F)
private val AppsMuted = Color(0xFFB2C0B7)

private data class InstalledAppItem(
    val applicationInfo: ApplicationInfo,
    val label: String,
    val packageName: String,
    val versionName: String,
    val splitCount: Int,
    val isSystem: Boolean,
    val iconBitmap: Bitmap?
)

private data class ExtractedApp(val baseApk: File, val outputDirectory: File, val apkCount: Int)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun InstalledAppsScreen(
    onBack: () -> Unit,
    onOpenApk: (File) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var showSystemApps by remember { mutableStateOf(false) }
    var apps by remember { mutableStateOf<List<InstalledAppItem>>(emptyList()) }
    var isLoading by remember { mutableStateOf(true) }
    var extractingPackage by remember { mutableStateOf<String?>(null) }
    var extractedApp by remember { mutableStateOf<ExtractedApp?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(query, showSystemApps) {
        isLoading = true
        apps = withContext(Dispatchers.IO) {
            loadInstalledApps(context, query, showSystemApps)
        }
        isLoading = false
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = AppsBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text("Installed applications", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("EXTRACT BASE APK + SPLIT APKs", color = AppsMuted, fontSize = 9.sp, letterSpacing = 1.3.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = AppsGreen) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = AppsBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                modifier = Modifier.fillMaxWidth(),
                singleLine = true,
                placeholder = { Text("Search installed apps…") },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = AppsGreen) }
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(checked = showSystemApps, onCheckedChange = { showSystemApps = it })
                Text("Include system applications", color = AppsMuted, fontSize = 11.sp)
                Spacer(Modifier.weight(1f))
                Text("${apps.size} apps", color = AppsMuted, fontSize = 10.sp)
            }
            when {
                isLoading -> Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(color = AppsGreen)
                    Text("Reading installed packages…", color = AppsMuted, modifier = Modifier.padding(top = 10.dp))
                }
                apps.isEmpty() -> Column(
                    Modifier.weight(1f).fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Icon(Icons.Filled.Android, contentDescription = null, tint = AppsMuted, modifier = Modifier.size(42.dp))
                    Text("No matching applications", color = Color.White, fontWeight = FontWeight.Bold)
                    Text("Try another search or include system applications.", color = AppsMuted, fontSize = 11.sp)
                }
                else -> LazyColumn(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(apps, key = { it.packageName }) { app ->
                        Card(colors = CardDefaults.cardColors(containerColor = AppsSurface)) {
                            Row(
                                Modifier.fillMaxWidth().padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (app.iconBitmap != null) {
                                    Image(
                                        bitmap = app.iconBitmap.asImageBitmap(),
                                        contentDescription = "${app.label} icon",
                                        modifier = Modifier.size(42.dp)
                                    )
                                } else {
                                    Icon(Icons.Filled.Android, contentDescription = null, tint = AppsGreen, modifier = Modifier.size(42.dp))
                                }
                                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(app.label, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                    Text(app.packageName, color = AppsMuted, fontSize = 9.sp, maxLines = 1)
                                    Text("Version ${app.versionName} · ${1 + app.splitCount} APK file(s)${if (app.isSystem) " · System" else ""}", color = AppsMuted, fontSize = 9.sp)
                                }
                                Button(
                                    enabled = extractingPackage == null,
                                    onClick = {
                                        extractingPackage = app.packageName
                                        errorMessage = null
                                        scope.launch {
                                            val result = runCatching {
                                                withContext(Dispatchers.IO) { extractInstalledPackage(context, app) }
                                            }
                                            result.onSuccess { extractedApp = it }
                                                .onFailure { errorMessage = it.message ?: "APK extraction failed." }
                                            extractingPackage = null
                                        }
                                    }
                                ) {
                                    if (extractingPackage == app.packageName) CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                                    else Text("Extract", fontSize = 10.sp)
                                }
                            }
                        }
                    }
                }
            }
            errorMessage?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 11.sp) }
        }
    }

    extractedApp?.let { result ->
        AlertDialog(
            onDismissRequest = { extractedApp = null },
            title = { Text("APK extraction completed") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Extracted ${result.apkCount} APK file(s).", color = Color.White)
                    Text("Base APK: ${result.baseApk.name}", color = AppsMuted, fontSize = 11.sp)
                    Text("Private workspace: ${result.outputDirectory.absolutePath}", color = AppsMuted, fontSize = 10.sp)
                    Text("Split APKs are saved beside the base APK.", color = AppsMuted, fontSize = 10.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    val base = result.baseApk
                    extractedApp = null
                    onOpenApk(base)
                }) { Text("Decode base APK", color = AppsGreen) }
            },
            dismissButton = { TextButton(onClick = { extractedApp = null }) { Text("Close") } },
            containerColor = AppsSurface
        )
    }
}

@Suppress("DEPRECATION")
private fun loadInstalledApps(context: Context, query: String, includeSystem: Boolean): List<InstalledAppItem> {
    val pm = context.packageManager
    return pm.getInstalledApplications(0).asSequence()
        .filter { includeSystem || (it.flags and ApplicationInfo.FLAG_SYSTEM) == 0 }
        .mapNotNull { info ->
            val packageName = info.packageName ?: return@mapNotNull null
            val label = runCatching { pm.getApplicationLabel(info).toString() }.getOrDefault(packageName)
            if (query.isNotBlank() && !label.contains(query, true) && !packageName.contains(query, true)) return@mapNotNull null
            val packageInfo = runCatching {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                    pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0L))
                } else {
                    pm.getPackageInfo(packageName, 0)
                }
            }.getOrNull()
            InstalledAppItem(
                applicationInfo = info,
                label = label,
                packageName = packageName,
                versionName = packageInfo?.versionName ?: "Unknown",
                splitCount = info.splitSourceDirs?.size ?: 0,
                isSystem = (info.flags and ApplicationInfo.FLAG_SYSTEM) != 0,
                iconBitmap = runCatching { pm.getApplicationIcon(info).toBitmap(96, 96) }.getOrNull()
            )
        }
        .sortedBy { it.label.lowercase(Locale.ROOT) }
        .toList()
}

private fun extractInstalledPackage(context: Context, app: InstalledAppItem): ExtractedApp {
    val source = File(app.applicationInfo.sourceDir ?: error("Base APK path is unavailable."))
    require(source.isFile && source.canRead()) { "Android did not allow reading the installed base APK." }
    val outputRoot = File(context.filesDir, "installed-apks").apply { mkdirs() }
    val outputDirectory = File(outputRoot, "${app.packageName.replace('.', '_')}-${System.currentTimeMillis()}")
    check(outputDirectory.mkdirs()) { "Could not create extraction directory." }

    try {
        val base = File(outputDirectory, "base.apk")
        source.copyTo(base, overwrite = true)
        var count = 1
        app.applicationInfo.splitSourceDirs.orEmpty().forEachIndexed { index, path ->
            val split = File(path)
            require(split.isFile && split.canRead()) { "Could not read split APK ${split.name}." }
            split.copyTo(File(outputDirectory, "split_${index + 1}.apk"), overwrite = true)
            count++
        }
        File(outputDirectory, "package-info.txt").writeText(
            "Application: ${app.label}\nPackage: ${app.packageName}\nVersion: ${app.versionName}\nAPK files: $count\n",
            Charsets.UTF_8
        )
        return ExtractedApp(base, outputDirectory, count)
    } catch (error: Exception) {
        outputDirectory.deleteRecursively()
        throw error
    }
}
