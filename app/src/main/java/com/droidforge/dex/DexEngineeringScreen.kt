package com.droidforge.dex

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Divider
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.droidforge.ProfessionalEditorScreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale

private val DexGreen = Color(0xFF69E59A)
private val DexBackground = Color(0xFF101512)
private val DexSurface = Color(0xFF1B241F)
private val DexMuted = Color(0xFFB2C0B7)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DexEngineeringScreen(
    projectRoot: File,
    initialDexFile: File,
    onBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var dexFiles by remember(projectRoot.absolutePath) { mutableStateOf<List<File>>(emptyList()) }
    var selectedDex by remember(initialDexFile.absolutePath) { mutableStateOf(initialDexFile) }
    var inspection by remember { mutableStateOf<DexInspection?>(null) }
    var outputs by remember { mutableStateOf<List<SmaliOutput>>(emptyList()) }
    var activeOutput by remember { mutableStateOf<SmaliOutput?>(null) }
    var smaliFiles by remember { mutableStateOf<List<File>>(emptyList()) }
    var smaliQuery by remember { mutableStateOf("") }
    var editorFile by remember { mutableStateOf<File?>(null) }
    var isBusy by remember { mutableStateOf(false) }
    var operationLabel by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    fun refreshSmali(output: SmaliOutput?) {
        activeOutput = output
        if (output == null) {
            smaliFiles = emptyList()
            return
        }
        scope.launch {
            smaliFiles = withContext(Dispatchers.IO) {
                DexEngine.listSmaliFiles(output.outputDirectory, smaliQuery)
            }
        }
    }

    fun refreshDexFiles() {
        scope.launch {
            dexFiles = withContext(Dispatchers.IO) { DexEngine.findDexFiles(projectRoot) }
            if (dexFiles.none { it.absolutePath == selectedDex.absolutePath } && selectedDex.exists()) {
                dexFiles = (dexFiles + selectedDex).distinctBy { it.absolutePath }
            }
        }
    }

    LaunchedEffect(projectRoot.absolutePath) {
        val loaded = withContext(Dispatchers.IO) {
            DexEngine.findDexFiles(projectRoot) to DexEngine.findExistingOutputs(projectRoot)
        }
        dexFiles = loaded.first
        outputs = loaded.second
        activeOutput = loaded.second.firstOrNull()
        if (dexFiles.none { it.absolutePath == selectedDex.absolutePath } && selectedDex.exists()) {
            dexFiles = (dexFiles + selectedDex).distinctBy { it.absolutePath }
        }
    }

    LaunchedEffect(selectedDex.absolutePath) {
        inspection = null
        errorMessage = null
        val result = runCatching {
            withContext(Dispatchers.IO) { DexEngine.inspectDex(selectedDex) }
        }
        result.onSuccess { inspection = it }
            .onFailure { errorMessage = it.message ?: "Could not inspect DEX file." }
    }

    LaunchedEffect(activeOutput?.outputDirectory?.absolutePath, smaliQuery) {
        val output = activeOutput ?: return@LaunchedEffect
        smaliFiles = withContext(Dispatchers.IO) {
            DexEngine.listSmaliFiles(output.outputDirectory, smaliQuery)
        }
    }

    BackHandler(enabled = editorFile == null) { onBack() }

    editorFile?.let { file ->
        ProfessionalEditorScreen(
            initialFile = file,
            root = activeOutput?.outputDirectory ?: projectRoot,
            onClose = {
                editorFile = null
                refreshSmali(activeOutput)
            },
            onSaved = { saved ->
                statusMessage = "Saved ${saved.name}"
                refreshSmali(activeOutput)
            }
        )
        return
    }

    fun disassembleOne(file: File) {
        if (isBusy) return
        isBusy = true
        operationLabel = "Disassembling ${file.name}…"
        errorMessage = null
        statusMessage = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) { DexEngine.disassemble(file, projectRoot) }
            }
            result.onSuccess { output ->
                outputs = (outputs + output).distinctBy { it.outputDirectory.absolutePath }
                refreshSmali(output)
                statusMessage = "Disassembled ${output.smaliFileCount} Smali classes from ${file.name}"
            }.onFailure {
                errorMessage = it.message ?: "DEX disassembly failed."
            }
            isBusy = false
            operationLabel = ""
        }
    }

    fun disassembleAll() {
        if (isBusy) return
        val candidates = dexFiles.toList()
        if (candidates.isEmpty()) {
            errorMessage = "No DEX files were found in this project."
            return
        }
        isBusy = true
        errorMessage = null
        statusMessage = null
        scope.launch {
            val completed = mutableListOf<SmaliOutput>()
            var failure: String? = null
            candidates.forEachIndexed { index, file ->
                if (failure == null) {
                    operationLabel = "Disassembling ${index + 1}/${candidates.size}: ${file.name}"
                    val result = runCatching {
                        withContext(Dispatchers.IO) { DexEngine.disassemble(file, projectRoot) }
                    }
                    result.onSuccess { completed += it }
                        .onFailure { failure = "${file.name}: ${it.message}" }
                }
            }
            outputs = (outputs + completed).distinctBy { it.outputDirectory.absolutePath }
            completed.lastOrNull()?.let { refreshSmali(it) }
            if (failure == null) {
                statusMessage = "Disassembled ${completed.size} DEX file(s)."
            } else {
                errorMessage = "Stopped after ${completed.size} DEX file(s). $failure"
            }
            isBusy = false
            operationLabel = ""
        }
    }

    fun assembleCurrent() {
        val output = activeOutput ?: return
        if (isBusy) return
        isBusy = true
        operationLabel = "Assembling Smali sources…"
        errorMessage = null
        statusMessage = null
        scope.launch {
            val result = runCatching {
                withContext(Dispatchers.IO) {
                    DexEngine.assemble(output.outputDirectory, projectRoot)
                }
            }
            result.onSuccess {
                statusMessage = "Created ${it.name} (${formatDexBytes(it.length())}). Original DEX was not changed."
            }.onFailure {
                errorMessage = it.message ?: "Smali assembly failed."
            }
            isBusy = false
            operationLabel = ""
        }
    }

    Scaffold(
        containerColor = DexBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text("DEX Engineering", color = Color.White, fontWeight = FontWeight.Bold, fontSize = 18.sp)
                        Text("MULTI-DEX • SMALI WORKSPACE", color = DexMuted, fontSize = 9.sp, letterSpacing = 1.1.sp)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Back", tint = DexGreen)
                    }
                },
                actions = {
                    IconButton(onClick = { refreshDexFiles() }, enabled = !isBusy) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh DEX files", tint = DexGreen)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = DexBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 14.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Card(
                colors = CardDefaults.cardColors(containerColor = DexSurface),
                shape = RoundedCornerShape(16.dp)
            ) {
                Column(Modifier.fillMaxWidth().padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Filled.Code, contentDescription = null, tint = DexGreen, modifier = Modifier.size(22.dp))
                        Text("  DEX FILES (${dexFiles.size})", color = DexGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold)
                    }
                    if (dexFiles.isEmpty()) {
                        Text("No DEX files found. Open a decoded APK project containing classes.dex.", color = DexMuted, fontSize = 12.sp)
                    } else {
                        dexFiles.forEach { file ->
                            val isSelected = file.absolutePath == selectedDex.absolutePath
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(if (isSelected) Color(0xFF26392D) else Color.Transparent, RoundedCornerShape(9.dp))
                                    .clickable(enabled = !isBusy) { selectedDex = file }
                                    .padding(horizontal = 9.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Description, contentDescription = null, tint = if (isSelected) DexGreen else DexMuted)
                                Column(Modifier.weight(1f).padding(start = 9.dp)) {
                                    Text(file.name, color = Color.White, fontSize = 12.sp, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Normal)
                                    Text(file.relativePathFrom(projectRoot), color = DexMuted, fontSize = 9.sp)
                                }
                                Text(formatDexBytes(file.length()), color = DexMuted, fontSize = 10.sp)
                            }
                        }
                    }

                    if (inspection != null) {
                        Divider(color = Color(0xFF35443A))
                        val info = inspection!!
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DexMetric("DEX version", info.version)
                            DexMetric("Classes", info.classCount.toString())
                            DexMetric("Methods", info.methodCount.toString())
                        }
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                            DexMetric("Fields", info.fieldCount.toString())
                            DexMetric("Types", info.typeCount.toString())
                            DexMetric("Strings", info.stringCount.toString())
                        }
                    } else if (errorMessage != null) {
                        Text(errorMessage!!, color = Color(0xFFFFB4AB), fontSize = 11.sp)
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Button(
                            onClick = { disassembleOne(selectedDex) },
                            enabled = !isBusy && selectedDex.exists(),
                            modifier = Modifier.weight(1f),
                            colors = ButtonDefaults.buttonColors(containerColor = DexGreen, contentColor = Color(0xFF062012))
                        ) {
                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(17.dp))
                            Spacer(Modifier.width(5.dp))
                            Text("Disassemble", fontSize = 11.sp, fontWeight = FontWeight.Bold)
                        }
                        OutlinedButton(
                            onClick = { disassembleAll() },
                            enabled = !isBusy && dexFiles.size > 1,
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Disassemble all", fontSize = 11.sp)
                        }
                    }
                }
            }

            if (isBusy) {
                Card(colors = CardDefaults.cardColors(containerColor = DexSurface)) {
                    Row(Modifier.fillMaxWidth().padding(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(color = DexGreen, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("  $operationLabel", color = DexMuted, fontSize = 11.sp)
                    }
                }
            }

            if (statusMessage != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, tint = DexGreen, modifier = Modifier.size(17.dp))
                    Text("  ${statusMessage!!}", color = DexGreen, fontSize = 10.sp)
                }
            }
            if (errorMessage != null && inspection != null) {
                Text(errorMessage!!, color = Color(0xFFFFB4AB), fontSize = 11.sp)
            }

            if (outputs.isNotEmpty()) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("SMALI OUTPUTS (${outputs.size})", color = DexGreen, fontSize = 11.sp, fontWeight = FontWeight.Bold, modifier = Modifier.weight(1f))
                    Text(activeOutput?.smaliFileCount?.let { "$it classes" } ?: "", color = DexMuted, fontSize = 10.sp)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    outputs.forEach { output ->
                        val selected = activeOutput?.outputDirectory == output.outputDirectory
                        OutlinedButton(
                            onClick = { refreshSmali(output) },
                            enabled = !isBusy,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = if (selected) DexGreen else DexMuted)
                        ) {
                            Text(output.dexFile.nameWithoutExtension, fontSize = 10.sp)
                        }
                    }
                }
                OutlinedTextField(
                    value = smaliQuery,
                    onValueChange = { smaliQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("Search Smali classes…", color = DexMuted) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null, tint = DexGreen) }
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${smaliFiles.size} matching Smali files", color = DexMuted, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    OutlinedButton(onClick = { assembleCurrent() }, enabled = !isBusy && activeOutput != null) {
                        Icon(Icons.Filled.Build, contentDescription = null, modifier = Modifier.size(15.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Assemble DEX", fontSize = 10.sp)
                    }
                }
                if (smaliFiles.isEmpty()) {
                    Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Text("No matching Smali classes.", color = DexMuted, fontSize = 12.sp)
                    }
                } else {
                    LazyColumn(
                        Modifier.weight(1f).fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(smaliFiles, key = { it.absolutePath }) { file ->
                            Row(
                                Modifier.fillMaxWidth()
                                    .background(DexSurface, RoundedCornerShape(9.dp))
                                    .clickable { editorFile = file }
                                    .padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(Icons.Filled.Code, contentDescription = null, tint = DexGreen, modifier = Modifier.size(18.dp))
                                Column(Modifier.weight(1f).padding(start = 9.dp)) {
                                    Text(file.name, color = Color.White, fontSize = 11.sp, maxLines = 1)
                                    Text(file.relativePathFrom(activeOutput!!.outputDirectory), color = DexMuted, fontSize = 9.sp, maxLines = 1)
                                }
                                Text(formatDexBytes(file.length()), color = DexMuted, fontSize = 9.sp)
                            }
                        }
                    }
                }
            } else {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = null, tint = DexMuted, modifier = Modifier.size(42.dp))
                        Text("No Smali output yet", color = Color.White, fontWeight = FontWeight.SemiBold)
                        Text("Select a DEX file and disassemble it to create editable Smali sources.", color = DexMuted, fontSize = 11.sp)
                    }
                }
            }

            Text(
                "Original DEX files are never overwritten. Smali output and rebuilt DEX files are saved in this project.",
                color = DexMuted, fontSize = 9.sp
            )
        }
    }
}

@Composable
private fun DexMetric(label: String, value: String) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(label, color = DexMuted, fontSize = 9.sp)
        Text(value, color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Bold)
    }
}

private fun File.relativePathFrom(root: File): String =
    runCatching { relativeTo(root).invariantSeparatorsPath }.getOrDefault(name)

private fun formatDexBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
