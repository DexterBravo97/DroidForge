package com.droidforge

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.darkColorScheme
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
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidforge.decoder.ApkDecodeResult
import com.droidforge.decoder.ApkDecoder
import com.droidforge.decoder.DecodedFile
import com.droidforge.dex.DexEngineeringScreen
import com.droidforge.apk.ApkEngineeringScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private val ForgeGreen = Color(0xFF69E59A)
private val ForgeBackground = Color(0xFF101512)
private val ForgeSurface = Color(0xFF1B241F)
private val ForgeMuted = Color(0xFFB2C0B7)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent {
            MaterialTheme(
                colorScheme = darkColorScheme(
                    primary = ForgeGreen,
                    onPrimary = Color(0xFF062012),
                    background = ForgeBackground,
                    surface = ForgeSurface,
                    onSurface = Color(0xFFEAF3ED),
                    secondary = ForgeMuted
                )
            ) {
                DroidForgeApp()
            }
        }
    }
}

@Composable
private fun DroidForgeApp() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val homeRoot = remember(context) {
        File(context.filesDir, "decoded-apks").apply { mkdirs() }
    }

    var showSplash by remember { mutableStateOf(true) }
    var showDecoder by remember { mutableStateOf(false) }
    var showWorkspace by remember { mutableStateOf(false) }
    var showProjects by remember { mutableStateOf(false) }
    var showInstalledApps by remember { mutableStateOf(false) }
    var isDecoding by remember { mutableStateOf(false) }
    var decodeResult by remember { mutableStateOf<ApkDecodeResult?>(null) }
    var decodeError by remember { mutableStateOf<String?>(null) }
    var dexRequest by remember { mutableStateOf<Pair<File, File>?>(null) }
    var editorRequest by remember { mutableStateOf<File?>(null) }
    var engineeringRequest by remember { mutableStateOf<File?>(null) }

    LaunchedEffect(Unit) {
        delay(1050)
        showSplash = false
    }

    fun decodeSelectedApk(uri: Uri) {
        showDecoder = true
        showWorkspace = false
        showProjects = false
        showInstalledApps = false
        editorRequest = null
        isDecoding = true
        decodeResult = null
        decodeError = null
        scope.launch {
            try {
                decodeResult = withContext(Dispatchers.IO) {
                    ApkDecoder(context.applicationContext).decode(uri)
                }
            } catch (exception: Exception) {
                decodeError = exception.message ?: "APK decoding failed."
            } finally {
                isDecoding = false
            }
        }
    }

    val apkPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        if (uri != null) decodeSelectedApk(uri)
    }

    val selectApk = {
        apkPicker.launch(
            arrayOf(
                "application/vnd.android.package-archive",
                "application/octet-stream",
                "application/zip"
            )
        )
    }

    val openApkFile: (File) -> Unit = { file ->
        if (file.isFile && file.extension.equals("apk", ignoreCase = true)) {
            decodeSelectedApk(Uri.fromFile(file))
        }
    }

    when {
        showSplash -> DroidForgeSplash()

        dexRequest != null -> DexEngineeringScreen(
            projectRoot = dexRequest!!.second,
            initialDexFile = dexRequest!!.first,
            onBack = { dexRequest = null }
        )

        editorRequest != null -> ProfessionalEditorScreen(
            initialFile = editorRequest!!,
            root = editorRequest!!.parentFile ?: homeRoot,
            onClose = { editorRequest = null },
            onSaved = { /* File is saved in place; refresh happens when the folder is revisited. */ }
        )

        engineeringRequest != null -> ApkEngineeringScreen(
            projectRoot = engineeringRequest!!,
            projectName = engineeringRequest!!.name,
            onBack = { engineeringRequest = null },
            onOpenEditor = { file -> editorRequest = file }
        )

        showInstalledApps -> InstalledAppsScreen(
            onBack = { showInstalledApps = false },
            onOpenApk = openApkFile
        )

        showWorkspace && decodeResult != null -> WorkspaceScreen(
            root = decodeResult!!.outputDirectory,
            projectName = decodeResult!!.metadata.appName,
            onBack = {
                showWorkspace = false
                decodeResult = null
            },
            isHome = false,
            onSelectApk = selectApk,
            onOpenApkFile = openApkFile,
            onOpenApkUri = ::decodeSelectedApk,
            onOpenDexFile = { file, projectRoot -> dexRequest = file to projectRoot },
            onOpenApkEngineering = { root -> engineeringRequest = root }
        )

        showDecoder -> ApkDecoderScreen(
            isDecoding = isDecoding,
            result = decodeResult,
            error = decodeError,
            onBack = {
                showDecoder = false
                decodeResult = null
                decodeError = null
            },
            onSelectAnother = selectApk,
            onOpenWorkspace = { showWorkspace = true; showDecoder = false }
        )

        showProjects -> WorkspaceScreen(
            root = homeRoot,
            projectName = "Project library",
            onBack = { showProjects = false },
            isHome = true,
            onSelectApk = selectApk,
            onOpenApkFile = openApkFile,
            onOpenApkUri = ::decodeSelectedApk,
            onOpenDexFile = { file, projectRoot -> dexRequest = file to projectRoot }
        )

        else -> DeviceFileManagerScreen(
            onOpenApk = openApkFile,
            onOpenEditor = { file -> editorRequest = file },
            onOpenInstalledApps = { showInstalledApps = true },
            onOpenProjects = { showProjects = true }
        )
    }
}

@Composable
private fun DroidForgeSplash() {
    Surface(modifier = Modifier.fillMaxSize(), color = ForgeBackground) {
        Column(
            modifier = Modifier.fillMaxSize().padding(28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                modifier = Modifier
                    .size(104.dp)
                    .background(ForgeGreen.copy(alpha = 0.14f), RoundedCornerShape(30.dp)),
                contentAlignment = Alignment.Center
            ) {
                Icon(Icons.Filled.Android, contentDescription = "DroidForge", tint = ForgeGreen, modifier = Modifier.size(66.dp))
            }
            Spacer(Modifier.height(24.dp))
            Text("DroidForge", color = Color.White, fontSize = 34.sp, fontWeight = FontWeight.ExtraBold, letterSpacing = (-0.8).sp)
            Text("ANDROID ENGINEERING TOOLKIT", color = ForgeMuted, fontSize = 11.sp, letterSpacing = 2.2.sp)
            Spacer(Modifier.height(18.dp))
            Text("DECODE. EDIT. REBUILD.", color = ForgeGreen, fontSize = 13.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.6.sp)
            Spacer(Modifier.height(34.dp))
            CircularProgressIndicator(color = ForgeGreen, strokeWidth = 2.dp, modifier = Modifier.size(24.dp))
            Spacer(Modifier.height(15.dp))
            Text("Preparing your workspace", color = ForgeMuted, fontSize = 12.sp)
            Spacer(Modifier.height(24.dp))
            Text("Sheheran Nazar · Sri Lankan Android Developer", color = ForgeMuted, fontSize = 10.sp)
        }
    }
}

@Composable
private fun ApkDecoderScreen(
    isDecoding: Boolean,
    result: ApkDecodeResult?,
    error: String?,
    onBack: () -> Unit,
    onSelectAnother: () -> Unit,
    onOpenWorkspace: () -> Unit
) {
    var previewFile by remember { mutableStateOf<File?>(null) }
    Surface(modifier = Modifier.fillMaxSize(), color = ForgeBackground) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = ForgeGreen)
                }
                Column {
                    Text("APK Decoder", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
                    Text("Offline APK inspection", color = ForgeMuted, fontSize = 12.sp)
                }
            }

            if (isDecoding) {
                Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface)) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CircularProgressIndicator(color = ForgeGreen)
                        Text("Decoding APK…", color = Color.White, fontWeight = FontWeight.Bold)
                        Text("Extracting files and converting compiled XML. Keep DroidForge open.", color = ForgeMuted, textAlign = TextAlign.Center)
                    }
                }
            }

            if (error != null) {
                Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("Decoding failed", color = Color(0xFFFF8A80), fontWeight = FontWeight.Bold)
                        Text(error, color = ForgeMuted, fontSize = 13.sp)
                        Button(onClick = onSelectAnother, colors = ButtonDefaults.buttonColors(containerColor = ForgeGreen, contentColor = Color(0xFF062012))) {
                            Text("Choose another APK")
                        }
                    }
                }
            }

            if (result != null) {
                val info = result.metadata
                Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface), shape = RoundedCornerShape(18.dp)) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("DECODE COMPLETED", color = ForgeGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                        Text(info.appName, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.Bold)
                        MetadataLine("Package", info.packageName)
                        MetadataLine("Version", "${info.versionName} (${info.versionCode})")
                        MetadataLine("Minimum SDK", info.minSdk?.toString() ?: "Not available")
                        MetadataLine("Target SDK", info.targetSdk?.toString() ?: "Not available")
                        Divider(color = Color(0xFF35443A))
                        MetadataLine("Files extracted", result.totalFileCount.toString())
                        MetadataLine("XML files decoded", result.decodedXmlCount.toString())
                        MetadataLine("Extracted size", formatBytes(result.extractedBytes))
                        Text("Workspace: ${result.outputDirectory.absolutePath}", color = ForgeMuted, fontSize = 10.sp)
                    }
                }

                Button(
                    onClick = onOpenWorkspace,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = ForgeGreen, contentColor = Color(0xFF062012))
                ) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Text("  Open Advanced File Workspace", fontWeight = FontWeight.Bold)
                }

                if (result.warnings.isNotEmpty()) {
                    Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface)) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                            Text("Some files need attention", color = Color(0xFFFFD180), fontWeight = FontWeight.Bold)
                            result.warnings.take(8).forEach { Text("• $it", color = ForgeMuted, fontSize = 11.sp) }
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("REQUESTED PERMISSIONS (${info.permissions.size})", color = ForgeGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        if (info.permissions.isEmpty()) {
                            Text("No requested permissions found.", color = ForgeMuted, fontSize = 12.sp)
                        } else {
                            info.permissions.take(40).forEach { Text("• $it", color = ForgeMuted, fontSize = 11.sp) }
                            if (info.permissions.size > 40) Text("And ${info.permissions.size - 40} more…", color = ForgeMuted, fontSize = 11.sp)
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Description, contentDescription = null, tint = ForgeGreen)
                            Text("  DECODED FILES (${result.totalFileCount})", color = Color.White, fontWeight = FontWeight.Bold)
                        }
                        Text("Tap a text or XML file to preview it. Binary files are extracted unchanged.", color = ForgeMuted, fontSize = 11.sp)
                        result.files.take(30).forEach { item ->
                            DecodedFileRow(item) {
                                previewFile = File(result.outputDirectory, item.relativePath)
                            }
                        }
                        if (result.totalFileCount > 30) {
                            Text("Showing 30 preview entries. Open the workspace to browse all ${result.totalFileCount} files.", color = ForgeMuted, fontSize = 11.sp)
                        }
                    }
                }

                Card(colors = CardDefaults.cardColors(containerColor = ForgeSurface)) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text("ACTIVITIES (${info.activities.size})", color = ForgeGreen, fontWeight = FontWeight.Bold, fontSize = 12.sp)
                        if (info.activities.isEmpty()) Text("No activities listed.", color = ForgeMuted, fontSize = 12.sp)
                        else info.activities.take(30).forEach { Text("• $it", color = ForgeMuted, fontSize = 11.sp) }
                    }
                }

                OutlinedButton(onClick = onSelectAnother, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = null)
                    Text("  Decode another APK")
                }
            }
        }
    }

    previewFile?.let { file ->
        val extension = file.extension.lowercase()
        val isText = extension in setOf("xml", "txt", "json", "yaml", "yml", "properties", "smali", "html", "js", "kt", "java", "mf")
        val content = if (isText && file.exists()) {
            runCatching { file.readText().take(50_000) }.getOrElse { "Could not read this file: ${it.message}" }
        } else {
            "This is a binary file. It has been extracted unchanged. A binary/resource viewer will be added in a later development stage."
        }
        AlertDialog(
            onDismissRequest = { previewFile = null },
            title = { Text(file.name, color = Color.White) },
            text = {
                Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                    Text(content, color = ForgeMuted, fontSize = 11.sp)
                }
            },
            confirmButton = {
                TextButton(onClick = { previewFile = null }) { Text("Close", color = ForgeGreen) }
            },
            containerColor = ForgeSurface
        )
    }
}

@Composable
private fun MetadataLine(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
        Text(label, color = ForgeMuted, fontSize = 10.sp)
        Text(value, color = Color.White, fontSize = 12.sp)
    }
}

@Composable
private fun DecodedFileRow(file: DecodedFile, onClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onClick).padding(vertical = 7.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(Icons.Filled.Description, contentDescription = null, tint = ForgeGreen, modifier = Modifier.size(17.dp))
        Column(modifier = Modifier.weight(1f).padding(start = 9.dp, end = 8.dp)) {
            Text(file.relativePath, color = Color.White, fontSize = 11.sp)
            Text(formatBytes(file.sizeBytes), color = ForgeMuted, fontSize = 9.sp)
        }
        Text("Preview", color = ForgeGreen, fontSize = 10.sp)
    }
    Divider(color = Color(0xFF2A382F))
}

private fun formatBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format("%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format("%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}

private fun openLink(context: android.content.Context, url: String) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url))
    runCatching { context.startActivity(intent) }
}
