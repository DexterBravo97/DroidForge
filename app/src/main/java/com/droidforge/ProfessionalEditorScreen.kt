package com.droidforge

import android.graphics.Typeface
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.rosemoe.sora.event.ContentChangeEvent
import io.github.rosemoe.sora.widget.CodeEditor
import io.github.rosemoe.sora.widget.schemes.EditorColorScheme
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.Locale

private val EditorGreen = Color(0xFF69E59A)
private val EditorBackground = Color(0xFF101512)
private val EditorSurface = Color(0xFF1B241F)
private val EditorMuted = Color(0xFFB2C0B7)
private const val MAX_EDITABLE_TEXT_BYTES = 12L * 1024L * 1024L

/** Sora owns the text buffer and viewport renderer; Compose no longer re-renders the whole document per keystroke. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalEditorScreen(
    initialFile: File,
    root: File,
    onClose: () -> Unit,
    onSaved: (File) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isLoading by remember(initialFile.absolutePath) { mutableStateOf(true) }
    var loadError by remember(initialFile.absolutePath) { mutableStateOf<String?>(null) }
    var initialText by remember(initialFile.absolutePath) { mutableStateOf<String?>(null) }
    var editor by remember(initialFile.absolutePath) { mutableStateOf<CodeEditor?>(null) }
    var isDirty by remember(initialFile.absolutePath) { mutableStateOf(false) }
    var isSaving by remember { mutableStateOf(false) }
    var showCloseDialog by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var showFindReplace by remember { mutableStateOf(false) }
    var findQuery by remember { mutableStateOf("") }
    var replacementQuery by remember { mutableStateOf("") }

    LaunchedEffect(initialFile.absolutePath) {
        isLoading = true
        loadError = null
        initialText = null
        editor = null
        isDirty = false
        val loaded = runCatching {
            withContext(Dispatchers.IO) {
                require(initialFile.isFile) { "The selected path is not a file." }
                val length = initialFile.length()
                require(length <= MAX_EDITABLE_TEXT_BYTES) {
                    "This file is ${formatEditorBytes(length)}. The editable-file limit in this build is 12 MB."
                }
                initialFile.inputStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
            }
        }
        loaded.onSuccess { initialText = it }
            .onFailure { loadError = it.message ?: "Unable to read this file." }
        isLoading = false
    }

    LaunchedEffect(editor) {
        if (editor != null) initialText = null
    }

    suspend fun saveCurrent(): Boolean {
        val view = editor ?: return false
        val snapshot = view.text.toString()
        isSaving = true
        val result = runCatching {
            withContext(Dispatchers.IO) {
                val parent = initialFile.parentFile ?: error("File has no parent directory.")
                val temp = File(parent, initialFile.name + ".droidforge-tmp")
                val backup = File(parent, initialFile.name + ".droidforge-backup")
                FileOutputStream(temp).buffered().use { output ->
                    output.write(snapshot.toByteArray(Charsets.UTF_8))
                    output.flush()
                }
                if (initialFile.exists() && !backup.exists()) {
                    initialFile.copyTo(backup, overwrite = false)
                }
                if (!temp.renameTo(initialFile)) {
                    temp.copyTo(initialFile, overwrite = true)
                    temp.delete()
                }
                require(initialFile.length() == snapshot.toByteArray(Charsets.UTF_8).size.toLong()) {
                    "Saved file size verification failed."
                }
            }
        }
        isSaving = false
        result.onSuccess {
            isDirty = false
            statusMessage = "Saved ${initialFile.name}"
            onSaved(initialFile)
        }.onFailure {
            statusMessage = "Save failed: ${it.message ?: "Unknown error"}"
        }
        return result.isSuccess
    }

    fun closeOrConfirm() {
        if (isDirty) showCloseDialog = true else onClose()
    }

    BackHandler { closeOrConfirm() }

    Scaffold(
        containerColor = EditorBackground,
        topBar = {
            TopAppBar(
                title = {
                    Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                        Text(initialFile.name, color = Color.White, maxLines = 1, fontSize = 15.sp)
                        Text(
                            initialFile.parentFile?.absolutePath ?: root.absolutePath,
                            color = EditorMuted,
                            maxLines = 1,
                            fontSize = 9.sp
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { closeOrConfirm() }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Close editor", tint = EditorGreen)
                    }
                },
                actions = {
                    IconButton(onClick = { showFindReplace = true }, enabled = editor != null && !isSaving) {
                        Icon(Icons.Filled.Search, contentDescription = "Find and replace", tint = EditorGreen)
                    }
                    IconButton(onClick = { editor?.undo() }, enabled = editor != null && !isSaving) {
                        Icon(Icons.Filled.Undo, contentDescription = "Undo", tint = EditorGreen)
                    }
                    IconButton(onClick = { editor?.redo() }, enabled = editor != null && !isSaving) {
                        Icon(Icons.Filled.Redo, contentDescription = "Redo", tint = EditorGreen)
                    }
                    IconButton(onClick = { scope.launch { saveCurrent() } }, enabled = editor != null && !isSaving) {
                        Icon(Icons.Filled.Save, contentDescription = "Save", tint = EditorGreen)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EditorBackground)
            )
        }
    ) { padding ->
        Column(
            Modifier.fillMaxSize().padding(padding).padding(horizontal = 10.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(7.dp)
        ) {
            when {
                isLoading -> Surface(modifier = Modifier.weight(1f).fillMaxWidth(), color = EditorSurface) {
                    Column(
                        Modifier.fillMaxSize(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        CircularProgressIndicator(color = EditorGreen)
                        Text("Loading document off the UI thread…", color = EditorMuted, modifier = Modifier.padding(top = 12.dp))
                    }
                }
                loadError != null -> Surface(modifier = Modifier.weight(1f).fillMaxWidth(), color = EditorSurface) {
                    Column(
                        Modifier.fillMaxSize().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text("Cannot open this file", color = Color(0xFFFFB4AB), style = MaterialTheme.typography.titleMedium)
                        Text(loadError ?: "", color = EditorMuted, modifier = Modifier.padding(top = 8.dp))
                        TextButton(onClick = onClose) { Text("Back", color = EditorGreen) }
                    }
                }
                else -> {
                    val text = initialText ?: ""
                    AndroidView(
                        modifier = Modifier.weight(1f).fillMaxWidth(),
                        factory = { viewContext ->
                            CodeEditor(viewContext).apply {
                                setText(text)
                                typefaceText = Typeface.MONOSPACE
                                colorScheme.setColor(EditorColorScheme.WHOLE_BACKGROUND, android.graphics.Color.rgb(12, 18, 14))
                                colorScheme.setColor(EditorColorScheme.TEXT_NORMAL, android.graphics.Color.rgb(224, 237, 228))
                                subscribeAlways(ContentChangeEvent::class.java) { _ -> isDirty = true }
                                editor = this
                            }
                        },
                        update = { view -> if (editor !== view) editor = view },
                        onRelease = { view ->
                            if (editor === view) editor = null
                            view.release()
                        }
                    )
                    Row(
                        Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text("${initialFile.extension.uppercase(Locale.ROOT).ifBlank { "TEXT" }} • UTF-8", color = EditorMuted, fontSize = 10.sp)
                        Text(
                            when {
                                isSaving -> "Saving…"
                                isDirty -> "Unsaved changes"
                                statusMessage != null -> statusMessage!!
                                else -> "Ready"
                            },
                            color = if (isDirty) Color(0xFFFFD180) else EditorMuted,
                            fontSize = 10.sp,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }

    if (showFindReplace) {
        val currentText = editor?.text?.toString().orEmpty()
        val matches = TextEditOperations.countOccurrences(currentText, findQuery)
        AlertDialog(
            onDismissRequest = { showFindReplace = false },
            title = { Text("Find & Replace", color = Color.White) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(9.dp)) {
                    OutlinedTextField(
                        value = findQuery,
                        onValueChange = { findQuery = it },
                        label = { Text("Find (case-sensitive)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = replacementQuery,
                        onValueChange = { replacementQuery = it },
                        label = { Text("Replace with") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        if (findQuery.isBlank()) "Enter text to find."
                        else "$matches matching occurrence(s)",
                        color = EditorMuted,
                        fontSize = 11.sp
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = matches > 0 && !isSaving,
                    onClick = {
                        val view = editor
                        if (view != null && findQuery.isNotEmpty()) {
                            val before = view.text.toString()
                            val after = TextEditOperations.replaceAllLiteral(before, findQuery, replacementQuery)
                            if (after != before) {
                                view.setText(after)
                                isDirty = true
                                statusMessage = "Replaced $matches occurrence(s)"
                            }
                        }
                        showFindReplace = false
                    }
                ) { Text("Replace all", color = EditorGreen) }
            },
            dismissButton = {
                TextButton(onClick = { showFindReplace = false }) { Text("Close", color = EditorMuted) }
            },
            containerColor = EditorSurface
        )
    }

    if (showCloseDialog) {
        AlertDialog(
            onDismissRequest = { showCloseDialog = false },
            title = { Text("Unsaved changes") },
            text = { Text("Save changes to ${initialFile.name} before closing?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (saveCurrent()) {
                            showCloseDialog = false
                            onClose()
                        }
                    }
                }) { Text("Save & close", color = EditorGreen) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { showCloseDialog = false; onClose() }) {
                        Text("Discard", color = Color(0xFFFF8A80))
                    }
                    TextButton(onClick = { showCloseDialog = false }) { Text("Cancel") }
                }
            },
            containerColor = EditorSurface
        )
    }
}

private fun formatEditorBytes(bytes: Long): String = when {
    bytes >= 1024L * 1024L -> String.format(Locale.ROOT, "%.1f MB", bytes / (1024.0 * 1024.0))
    bytes >= 1024L -> String.format(Locale.ROOT, "%.1f KB", bytes / 1024.0)
    else -> "$bytes B"
}
