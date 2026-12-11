package com.droidforge.apk

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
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
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val EngineeringGreen = Color(0xFF69E59A)
private val EngineeringBackground = Color(0xFF101512)
private val EngineeringSurface = Color(0xFF1B241F)
private val EngineeringMuted = Color(0xFFB2C0B7)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ApkEngineeringScreen(
    projectRoot: File,
    projectName: String,
    onBack: () -> Unit,
    onOpenEditor: (File) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var resources by remember(projectRoot.absolutePath) { mutableStateOf<List<ResourceFile>>(emptyList()) }
    var resourceSummary by remember(projectRoot.absolutePath) { mutableStateOf<ResourceTableSummary?>(null) }
    var dexCount by remember(projectRoot.absolutePath) { mutableStateOf(0) }
    var selectedResource by remember { mutableStateOf<ResourceFile?>(null) }
    var resourceQuery by remember { mutableStateOf("") }
    var resourceCategory by remember { mutableStateOf("All") }
    var refreshKey by remember { mutableStateOf(0) }
    var isBusy by remember { mutableStateOf(false) }
    var operation by remember { mutableStateOf("") }
    var status by remember { mutableStateOf<String?>(null) }
    var error by remember { mutableStateOf<String?>(null) }
    var buildResult by remember { mutableStateOf<ApkBuildResult?>(null) }
    var signedApk by remember { mutableStateOf<File?>(null) }
    var pendingExport by remember { mutableStateOf<File?>(null) }
    var verification by remember { mutableStateOf<ApkSignatureReport?>(null) }
    var keyStoreFile by remember { mutableStateOf<File?>(null) }
    var keyStoreAlias by remember { mutableStateOf("") }
    var storePassword by remember { mutableStateOf("") }
    var keyPassword by remember { mutableStateOf("") }

    val resourceCategories = remember(resources) {
        listOf("All") + resources.map { it.category }.distinct().sorted()
    }
    val visibleResources = remember(resources, resourceQuery, resourceCategory) {
        resources.filter { item ->
            (resourceCategory == "All" || item.category == resourceCategory) &&
                (resourceQuery.isBlank() || item.relativePath.contains(resourceQuery.trim(), ignoreCase = true))
        }
    }

    // Keystore copies live only in this screen's private cache session.
    DisposableEffect(keyStoreFile) {
        onDispose { keyStoreFile?.delete() }
    }

    LaunchedEffect(projectRoot.absolutePath, refreshKey) {
        val result = withContext(Dispatchers.IO) {
            Triple(
                ResourceEngineering.listResources(projectRoot),
                File(projectRoot, "resources.arsc").takeIf { it.isFile }?.let {
                    runCatching { ResourceEngineering.inspectResourceTable(it) }.getOrNull()
                },
                com.droidforge.dex.DexEngine.findDexFiles(projectRoot).size
            )
        }
        resources = result.first
        resourceSummary = result.second
        dexCount = result.third
    }

    fun copyPickedUri(uri: android.net.Uri, prefix: String, suffix: String, callback: (File) -> Unit) {
        scope.launch {
            val copied = runCatching {
                withContext(Dispatchers.IO) {
                    val directory = File(context.cacheDir, "droidforge-$prefix").apply { mkdirs() }
                    val file = File(directory, "${System.currentTimeMillis()}-$suffix")
                    context.contentResolver.openInputStream(uri)?.use { input ->
                        file.outputStream().buffered().use { output -> input.copyTo(output, 64 * 1024) }
                    } ?: throw IllegalStateException("Could not read the selected file.")
                    file
                }
            }
            copied.onSuccess(callback).onFailure { error = it.message ?: "Import failed." }
        }
    }

    val replacementPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        val target = selectedResource?.file
        if (uri != null && target != null) {
            copyPickedUri(uri, "resource-replacement", target.extension) { replacement ->
                scope.launch {
                    val result = runCatching {
                        withContext(Dispatchers.IO) { ResourceEngineering.replaceResource(projectRoot, target, replacement) }
                    }
                    result.onSuccess {
                        status = "Replaced ${target.name}. Original backed up."
                        refreshKey++
                    }.onFailure { error = it.message ?: "Resource replacement failed." }
                }
            }
        }
    }

    val keyStorePicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) {
            val displayName = runCatching {
                context.contentResolver.query(uri, arrayOf(android.provider.OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                    if (cursor.moveToFirst()) cursor.getString(0) else null
                }
            }.getOrNull().orEmpty()
            val extension = displayName.substringAfterLast('.', "jks").lowercase(Locale.ROOT)
            copyPickedUri(uri, "keystore", extension) { keyStoreFile = it; status = "Keystore imported into private cache." }
        }
    }

    val apkVerifyPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) copyPickedUri(uri, "verify-apk", "verify.apk") { picked ->
            scope.launch {
                isBusy = true
                operation = "Verifying APK signature…"
                val result = runCatching { withContext(Dispatchers.IO) { ApkSigningEngine.verify(picked) } }
                result.onSuccess { verification = it; status = if (it.verified) "APK signature verified." else "APK signature verification failed." }
                    .onFailure { error = it.message ?: "APK verification failed." }
                isBusy = false
                operation = ""
            }
        }
    }

    val exportLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/vnd.android.package-archive")) { uri ->
        val source = pendingExport
        if (uri != null && source != null) {
            scope.launch {
                val result = runCatching {
                    withContext(Dispatchers.IO) {
                        context.contentResolver.openOutputStream(uri)?.use { output ->
                            source.inputStream().buffered().use { input -> input.copyTo(output, 64 * 1024) }
                        } ?: throw IllegalStateException("Could not open the selected export destination.")
                    }
                }
                result.onSuccess { status = "Exported ${source.name}." }
                    .onFailure { error = it.message ?: "APK export failed." }
            }
        }
        pendingExport = null
    }

    BackHandler { onBack() }

    Scaffold(
        containerColor = EngineeringBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("APK Engineering", color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Bold)
                        Text("RESOURCES • REBUILD • SIGN", color = EngineeringMuted, fontSize = 9.sp, letterSpacing = 1.1.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) { Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = EngineeringGreen) }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EngineeringBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).verticalScroll(rememberScrollState()).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(colors = CardDefaults.cardColors(containerColor = EngineeringSurface), shape = RoundedCornerShape(16.dp)) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                    Text("PROJECT", color = EngineeringGreen, fontSize = 10.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.2.sp)
                    Text(projectName, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                    Text("${resources.size} resource files • $dexCount DEX files", color = EngineeringMuted, fontSize = 11.sp)
                    resourceSummary?.let { summary ->
                        Text("resources.arsc • ${formatEngineeringBytes(summary.fileSize)} • ${summary.packageCountDeclared} package(s)", color = EngineeringMuted, fontSize = 10.sp)
                        summary.packages.take(3).forEach { pkg ->
                            Text("Package ${pkg.packageId}: ${pkg.packageName}", color = EngineeringMuted, fontSize = 10.sp)
                        }
                    } ?: Text("resources.arsc not found or unsupported by the current inspector.", color = EngineeringMuted, fontSize = 10.sp)
                }
            }

            Text("RESOURCE ENGINEERING", color = EngineeringGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text("Select a resource to inspect or replace. XML and resources.arsc are preserved in their original compiled form in this release.", color = EngineeringMuted, fontSize = 10.sp)
            if (resources.isEmpty()) {
                Text("No files were found under res/.", color = EngineeringMuted, fontSize = 12.sp)
            } else {
                OutlinedTextField(
                    value = resourceQuery,
                    onValueChange = { resourceQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    label = { Text("Search resource paths") }
                )
                LazyRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    items(resourceCategories) { category ->
                        FilterChip(
                            selected = resourceCategory == category,
                            onClick = { resourceCategory = category },
                            label = { Text(category, fontSize = 10.sp) }
                        )
                    }
                }
                Text("${visibleResources.size} matching resource(s)", color = EngineeringMuted, fontSize = 9.sp)
                if (visibleResources.isEmpty()) {
                    Text("No resources match this search/filter.", color = EngineeringMuted, fontSize = 12.sp)
                }
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(205.dp),
                    verticalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    items(visibleResources, key = { it.relativePath }) { item ->
                        val selected = selectedResource?.relativePath == item.relativePath
                        Row(
                            Modifier.fillMaxWidth()
                                .background(if (selected) Color(0xFF26392D) else EngineeringSurface, RoundedCornerShape(9.dp))
                                .clickable { selectedResource = item }
                                .padding(horizontal = 10.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, tint = EngineeringGreen, modifier = Modifier.size(18.dp))
                            Column(Modifier.weight(1f).padding(start = 8.dp)) {
                                Text(item.relativePath, color = Color.White, fontSize = 10.sp, maxLines = 1)
                                Text("${item.category} • ${formatEngineeringBytes(item.sizeBytes)}", color = EngineeringMuted, fontSize = 9.sp)
                            }
                            if (item.file.extension.lowercase(Locale.ROOT) == "xml") {
                                Text("XML", color = EngineeringMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { selectedResource?.let { onOpenEditor(it.file) } },
                        enabled = selectedResource?.file?.extension.equals("xml", true) || selectedResource?.file?.extension in setOf("txt", "json", "properties"),
                        modifier = Modifier.weight(1f)
                    ) { Icon(Icons.Filled.Code, contentDescription = null); Text(" Edit source", fontSize = 11.sp) }
                    Button(
                        onClick = { replacementPicker.launch(arrayOf("image/*", "audio/*", "video/*", "application/octet-stream", "text/plain")) },
                        enabled = selectedResource != null && ResourceEngineering.canReplace(selectedResource!!.file),
                        modifier = Modifier.weight(1f),
                        colors = ButtonDefaults.buttonColors(containerColor = EngineeringGreen, contentColor = Color(0xFF062012))
                    ) { Icon(Icons.Filled.Image, contentDescription = null); Text(" Replace", fontSize = 11.sp, fontWeight = FontWeight.Bold) }
                }
                OutlinedButton(
                    onClick = {
                        val target = selectedResource?.file ?: return@OutlinedButton
                        scope.launch {
                            val result = runCatching {
                                withContext(Dispatchers.IO) { ResourceEngineering.restoreOriginal(projectRoot, target) }
                            }
                            result.onSuccess {
                                status = "Restored original ${target.name}. Backup retained."
                                refreshKey++
                            }.onFailure { error = it.message ?: "Could not restore original resource." }
                        }
                    },
                    enabled = selectedResource?.let { ResourceEngineering.hasOriginalBackup(projectRoot, it.file) } == true && !isBusy,
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Restore original resource", fontSize = 10.sp) }
            }

            Divider(color = Color(0xFF35443A))
            Text("APK BUILD", color = EngineeringGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Text("Package the decoded project, restore original compiled XML, and include the latest assembled DEX outputs.", color = EngineeringMuted, fontSize = 10.sp)
            Button(
                onClick = {
                    scope.launch {
                        isBusy = true; operation = "Building unsigned APK…"; error = null; status = null
                        val result = runCatching { withContext(Dispatchers.IO) { ApkBuildEngine.buildUnsigned(projectRoot) } }
                        result.onSuccess { buildResult = it; status = "Unsigned APK created: ${it.unsignedApk.name}" }
                            .onFailure { error = it.message ?: "APK build failed." }
                        isBusy = false; operation = ""
                    }
                },
                enabled = !isBusy,
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = EngineeringGreen, contentColor = Color(0xFF062012))
            ) {
                Icon(Icons.Filled.Build, contentDescription = null)
                Text("  Build unsigned APK", fontWeight = FontWeight.Bold)
            }
            buildResult?.let { result ->
                Card(colors = CardDefaults.cardColors(containerColor = EngineeringSurface)) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("BUILD OUTPUT", color = EngineeringGreen, fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        Text(result.unsignedApk.absolutePath, color = Color.White, fontSize = 10.sp)
                        Text("${result.entryCount} entries • ${formatEngineeringBytes(result.unsignedApk.length())}", color = EngineeringMuted, fontSize = 10.sp)
                        Text("Container validation passed • ${result.validation.dexEntryCount} DEX • Manifest ${formatEngineeringBytes(result.validation.manifestSize)}", color = EngineeringGreen, fontSize = 10.sp)
                        Text("DEX replacements: ${result.replacedDexEntries.size} • Original XML restored: ${result.preservedBinaryXmlEntries.size}", color = EngineeringMuted, fontSize = 10.sp)
                        result.warnings.forEach { Text("• $it", color = Color(0xFFFFD180), fontSize = 9.sp) }
                    }
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(
                        onClick = { pendingExport = result.unsignedApk; exportLauncher.launch(result.unsignedApk.name) },
                        modifier = Modifier.weight(1f)
                    ) { Text("Export unsigned", fontSize = 10.sp) }
                }
            }

            Divider(color = Color(0xFF35443A))
            Text("SIGN & VERIFY", color = EngineeringGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, letterSpacing = 1.1.sp)
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                OutlinedButton(onClick = { keyStorePicker.launch(arrayOf("application/octet-stream", "application/x-java-keystore", "*/*")) }, modifier = Modifier.weight(1f)) {
                    Icon(Icons.Filled.Key, contentDescription = null); Text(" Select keystore", fontSize = 10.sp)
                }
                Text(keyStoreFile?.name ?: "No keystore", color = EngineeringMuted, fontSize = 9.sp, modifier = Modifier.weight(1f), maxLines = 1)
            }
            OutlinedTextField(
                value = keyStoreAlias, onValueChange = { keyStoreAlias = it }, label = { Text("Key alias") },
                singleLine = true, modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = storePassword, onValueChange = { storePassword = it }, label = { Text("Keystore password") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = keyPassword, onValueChange = { keyPassword = it }, label = { Text("Private-key password (leave blank if same)") },
                singleLine = true, visualTransformation = PasswordVisualTransformation(), keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password), modifier = Modifier.fillMaxWidth()
            )
            Button(
                onClick = {
                    val input = buildResult?.unsignedApk
                    val store = keyStoreFile
                    if (input == null || store == null) {
                        error = "Build an unsigned APK and select a keystore first."
                    } else {
                        scope.launch {
                            isBusy = true; operation = "Signing APK…"; error = null
                            val output = File(projectRoot, "build-output/${projectRoot.name}-signed-${System.currentTimeMillis()}.apk")
                            val result = runCatching {
                                withContext(Dispatchers.IO) {
                                    ApkSigningEngine.sign(input, output, store, storePassword.toCharArray(), keyStoreAlias.trim(), keyPassword.toCharArray(), keyStoreType(store))
                                }
                            }
                            result.onSuccess { signedApk = it; verification = withContext(Dispatchers.IO) { ApkSigningEngine.verify(it) }; status = "Signed APK created and verification completed." }
                                .onFailure { error = it.message ?: "APK signing failed." }
                            storePassword = ""; keyPassword = ""
                            isBusy = false; operation = ""
                        }
                    }
                },
                enabled = !isBusy && buildResult != null && keyStoreFile != null && keyStoreAlias.isNotBlank() && storePassword.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                colors = ButtonDefaults.buttonColors(containerColor = EngineeringGreen, contentColor = Color(0xFF062012))
            ) { Icon(Icons.Filled.Security, contentDescription = null); Text("  Sign APK (v1 / v2 / v3)", fontWeight = FontWeight.Bold) }
            signedApk?.let { output ->
                OutlinedButton(
                    onClick = { pendingExport = output; exportLauncher.launch(output.name) },
                    modifier = Modifier.fillMaxWidth()
                ) { Text("Export signed APK", fontSize = 11.sp) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = { apkVerifyPicker.launch(arrayOf("application/vnd.android.package-archive", "application/octet-stream", "*/*")) }, modifier = Modifier.weight(1f), enabled = !isBusy) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null); Text(" Verify selected APK", fontSize = 10.sp)
                }
                OutlinedButton(onClick = {
                    val signed = signedApk
                    if (signed == null) error = "No signed APK is available yet." else scope.launch {
                        isBusy = true; operation = "Verifying signature…"
                        val result = runCatching { withContext(Dispatchers.IO) { ApkSigningEngine.verify(signed) } }
                        result.onSuccess { verification = it; status = if (it.verified) "Signature verification passed." else "Signature verification failed." }
                            .onFailure { error = it.message ?: "Verification failed." }
                        isBusy = false; operation = ""
                    }
                }, modifier = Modifier.weight(1f), enabled = !isBusy && signedApk != null) { Text("Verify output", fontSize = 10.sp) }
            }
            verification?.let { report ->
                Card(colors = CardDefaults.cardColors(containerColor = EngineeringSurface)) {
                    Column(Modifier.fillMaxWidth().padding(11.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = if (report.verified) EngineeringGreen else Color(0xFFFF8A80))
                            Text(if (report.verified) " SIGNATURE VERIFIED" else " SIGNATURE NOT VERIFIED", color = if (report.verified) EngineeringGreen else Color(0xFFFF8A80), fontWeight = FontWeight.Bold, fontSize = 10.sp)
                        }
                        Text("V1: ${report.v1} • V2: ${report.v2} • V3: ${report.v3}", color = EngineeringMuted, fontSize = 10.sp)
                        report.signerSubject?.let { Text("Subject: $it", color = Color.White, fontSize = 9.sp) }
                        report.signerIssuer?.let { Text("Issuer: $it", color = EngineeringMuted, fontSize = 9.sp) }
                        report.certificateSerialHex?.let { Text("Serial: $it", color = EngineeringMuted, fontSize = 9.sp) }
                        report.certificateValidFrom?.let { Text("Valid from: $it", color = EngineeringMuted, fontSize = 9.sp) }
                        report.certificateValidUntil?.let { Text("Valid until: $it", color = EngineeringMuted, fontSize = 9.sp) }
                        report.certificateValidNow?.let { Text("Certificate currently valid: $it", color = if (it) EngineeringGreen else Color(0xFFFFB4AB), fontSize = 9.sp) }
                        report.certificateSha256?.let { Text("SHA-256: $it", color = EngineeringMuted, fontSize = 8.sp) }
                        report.errors.take(5).forEach { Text("Error: $it", color = Color(0xFFFFB4AB), fontSize = 9.sp) }
                        report.warnings.take(5).forEach { Text("Warning: $it", color = Color(0xFFFFD180), fontSize = 9.sp) }
                    }
                }
            }

            if (isBusy) Row(verticalAlignment = Alignment.CenterVertically) {
                CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = EngineeringGreen)
                Text("  $operation", color = EngineeringMuted, fontSize = 11.sp)
            }
            status?.let { Text(it, color = EngineeringGreen, fontSize = 10.sp) }
            error?.let { Text(it, color = Color(0xFFFFB4AB), fontSize = 10.sp) }
            Spacer(Modifier.height(12.dp))
        }
    }
}

private fun keyStoreType(file: File): String = when (file.extension.lowercase(Locale.ROOT)) {
    "p12", "pfx" -> "PKCS12"
    else -> "JKS"
}

private fun formatEngineeringBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
