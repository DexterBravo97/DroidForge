package com.droidforge

import android.util.Xml
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Redo
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Undo
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.io.File
import java.io.StringReader
import java.io.StringWriter
import java.util.Locale
import org.xmlpull.v1.XmlPullParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private val EditorGreen = Color(0xFF69E59A)
private val EditorBg = Color(0xFF101512)
private val EditorSurface = Color(0xFF1B241F)
private val EditorMuted = Color(0xFFB2C0B7)
private const val EDITOR_MAX_BYTES = 1024L * 1024L
private const val SYNTAX_HIGHLIGHT_MAX_CHARS = 128 * 1024

private class EditorDocument(val file: File, initialText: String) {
    var content by mutableStateOf(initialText)
    var savedContent by mutableStateOf(initialText)
    var fieldValue by mutableStateOf(TextFieldValue(initialText))
    val undo = mutableStateListOf<String>()
    val redo = mutableStateListOf<String>()
    var lastUndoSnapshotAtMs: Long = 0L
    val isDirty: Boolean get() = content != savedContent
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ProfessionalEditorScreen(
    initialFile: File,
    root: File,
    onClose: () -> Unit,
    onSaved: (File) -> Unit
) {
    val scope = rememberCoroutineScope()
    val documents = remember(root.absolutePath, initialFile.absolutePath) {
        mutableStateListOf<EditorDocument>()
    }
    var isLoadingInitialFile by remember(root.absolutePath, initialFile.absolutePath) { mutableStateOf(true) }
    var activePath by remember(root.absolutePath, initialFile.absolutePath) { mutableStateOf(initialFile.absolutePath) }
    var candidateFiles by remember(root.absolutePath) { mutableStateOf<List<File>>(emptyList()) }
    var isLoadingCandidates by remember { mutableStateOf(false) }
    var showOpenDialog by remember { mutableStateOf(false) }
    var showFindPanel by remember { mutableStateOf(false) }
    var showReplace by remember { mutableStateOf(false) }
    var regexEnabled by remember { mutableStateOf(false) }
    var matchCase by remember { mutableStateOf(false) }
    var findText by remember { mutableStateOf("") }
    var replaceText by remember { mutableStateOf("") }
    var showGoToLine by remember { mutableStateOf(false) }
    var goToLineText by remember { mutableStateOf("1") }
    var showMenu by remember { mutableStateOf(false) }
    var pendingClosePath by remember { mutableStateOf<String?>(null) }
    var showCloseDialog by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf<String?>(null) }

    val activeDocument = documents.firstOrNull { it.file.absolutePath == activePath } ?: documents.lastOrNull()

    LaunchedEffect(root.absolutePath, initialFile.absolutePath) {
        isLoadingInitialFile = true
        val initialText = withContext(Dispatchers.IO) { readEditorFile(initialFile) }
        documents.clear()
        documents.add(EditorDocument(initialFile, initialText))
        isLoadingInitialFile = false
    }

    LaunchedEffect(root.absolutePath, showOpenDialog) {
        if (showOpenDialog) {
            isLoadingCandidates = true
            candidateFiles = runCatching { withContext(Dispatchers.IO) {
                root.walkTopDown().maxDepth(20)
                    .onEnter { directory ->
                        directory == root || (!directory.name.startsWith(".droidforge-") && !directory.name.startsWith("."))
                    }
                    .filter { file ->
                        val relative = runCatching { file.relativeTo(root).invariantSeparatorsPath }.getOrDefault("")
                        file.isFile && isEditorFile(file) && file.length() <= EDITOR_MAX_BYTES &&
                            relative.split('/').none { it.startsWith(".droidforge-") || it.startsWith(".") }
                    }
                    .take(1500)
                    .toList()
            } }.getOrDefault(emptyList())
            isLoadingCandidates = false
        }
    }

    suspend fun saveDocument(document: EditorDocument): Boolean {
        val contentSnapshot = document.content
        return runCatching {
            withContext(Dispatchers.IO) {
                val temp = File(document.file.parentFile, document.file.name + ".droidforge-save")
                temp.writeText(contentSnapshot, Charsets.UTF_8)
                if (!temp.renameTo(document.file)) {
                    temp.copyTo(document.file, overwrite = true)
                    temp.delete()
                }
            }
            document.savedContent = contentSnapshot
            onSaved(document.file)
            true
        }.getOrElse {
            message = "Save failed: ${it.message ?: "Unknown error"}"
            false
        }
    }
    fun closeDocument(document: EditorDocument) {
        documents.remove(document)
        if (documents.isEmpty()) {
            onClose()
        } else if (activePath == document.file.absolutePath) {
            activePath = documents.last().file.absolutePath
        }
    }

    fun requestClose(document: EditorDocument?) {
        if (document == null) {
            onClose()
        } else if (document.isDirty) {
            pendingClosePath = document.file.absolutePath
            showCloseDialog = true
        } else {
            closeDocument(document)
        }
    }

    fun openDocument(file: File) {
        if (!file.canonicalPath.startsWith(root.canonicalPath + File.separator) && file.canonicalPath != root.canonicalPath) {
            message = "File is outside the decoded workspace"
            return
        }
        val existing = documents.firstOrNull { it.file.absolutePath == file.absolutePath }
        if (existing != null) {
            activePath = existing.file.absolutePath
            showOpenDialog = false
        } else if (file.length() > EDITOR_MAX_BYTES) {
            message = "Files larger than 1 MB are not yet supported in editable mode."
        } else {
            showOpenDialog = false
            message = "Opening ${file.name}…"
            scope.launch {
                val text = withContext(Dispatchers.IO) { readEditorFile(file) }
                documents.add(EditorDocument(file, text))
                activePath = file.absolutePath
                message = "Opened ${file.name}"
            }
        }
    }

    BackHandler(enabled = true) { requestClose(activeDocument) }

    Scaffold(
        containerColor = EditorBg,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(activeDocument?.file?.name.orEmpty() + if (activeDocument?.isDirty == true) " •" else "", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(activeDocument?.file?.relativeTo(root)?.invariantSeparatorsPath.orEmpty(), color = EditorMuted, fontSize = 10.sp, maxLines = 1)
                    }
                },
                navigationIcon = {
                    IconButton(onClick = { requestClose(activeDocument) }) {
                        Icon(Icons.Filled.ArrowBack, contentDescription = "Close editor", tint = EditorGreen)
                    }
                },
                actions = {
                    IconButton(onClick = { showOpenDialog = true }) { Icon(Icons.Filled.FolderOpen, contentDescription = "Open file", tint = EditorGreen) }
                    IconButton(onClick = { showFindPanel = !showFindPanel; showReplace = false }) { Icon(Icons.Filled.Search, contentDescription = "Find", tint = EditorGreen) }
                    IconButton(onClick = { activeDocument?.let { if (it.undo.isNotEmpty()) { it.redo.add(it.content); it.content = it.undo.removeAt(it.undo.lastIndex); it.fieldValue = TextFieldValue(it.content) } } }) {
                        Icon(Icons.Filled.Undo, contentDescription = "Undo", tint = if (activeDocument?.undo?.isNotEmpty() == true) EditorGreen else EditorMuted)
                    }
                    IconButton(onClick = { activeDocument?.let { if (it.redo.isNotEmpty()) { it.undo.add(it.content); it.content = it.redo.removeAt(it.redo.lastIndex); it.fieldValue = TextFieldValue(it.content) } } }) {
                        Icon(Icons.Filled.Redo, contentDescription = "Redo", tint = if (activeDocument?.redo?.isNotEmpty() == true) EditorGreen else EditorMuted)
                    }
                    IconButton(onClick = { activeDocument?.let { document -> scope.launch { if (saveDocument(document)) message = "Saved ${document.file.name}" } } }) {
                        Icon(Icons.Filled.Save, contentDescription = "Save", tint = if (activeDocument?.isDirty == true) EditorGreen else EditorMuted)
                    }
                    IconButton(onClick = { showMenu = true }) { Icon(Icons.Filled.MoreVert, contentDescription = "Editor tools", tint = EditorGreen) }
                    DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                        DropdownMenuItem(text = { Text("Go to line") }, onClick = { showMenu = false; showGoToLine = true })
                        DropdownMenuItem(text = { Text("Format XML") }, onClick = {
                            showMenu = false
                            activeDocument?.let { doc ->
                                if (!doc.file.extension.equals("xml", true)) {
                                    message = "XML formatting is available for XML files only"
                                } else if (doc.content.length > SYNTAX_HIGHLIGHT_MAX_CHARS) {
                                    message = "XML formatting is disabled for large files to keep editing responsive."
                                } else {
                                    val sourceSnapshot = doc.content
                                    message = "Formatting XML…"
                                    scope.launch {
                                        runCatching { withContext(Dispatchers.Default) { prettyPrintXml(sourceSnapshot) } }
                                            .onSuccess { formatted ->
                                                pushUndo(doc)
                                                doc.content = formatted
                                                doc.fieldValue = TextFieldValue(formatted)
                                                message = "XML formatted"
                                            }
                                            .onFailure { message = "XML formatting failed: ${it.message}" }
                                    }
                                }
                            }
                        })
                        DropdownMenuItem(text = { Text("Duplicate current line") }, onClick = { showMenu = false; activeDocument?.let { duplicateCurrentLine(it) } })
                        DropdownMenuItem(text = { Text("Toggle line comment") }, onClick = { showMenu = false; activeDocument?.let { toggleCurrentLineComment(it) } })
                        DropdownMenuItem(text = { Text("Select all") }, onClick = { showMenu = false; activeDocument?.let { it.fieldValue = TextFieldValue(it.content, selection = TextRange(0, it.content.length)) } })
                        DropdownMenuItem(text = { Text("Close current tab") }, onClick = { showMenu = false; requestClose(activeDocument) })
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = EditorBg)
            )
        }
    ) { padding ->
        Column(Modifier.fillMaxSize().padding(padding).padding(horizontal = 10.dp, vertical = 7.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
            Row(Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) {
                documents.forEach { document ->
                    val active = document.file.absolutePath == activePath
                    Row(
                        modifier = Modifier.background(if (active) Color(0xFF26392D) else EditorSurface, RoundedCornerShape(9.dp)).clickable { activePath = document.file.absolutePath }.padding(start = 9.dp, end = 3.dp, top = 5.dp, bottom = 5.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(document.file.name + if (document.isDirty) " •" else "", color = if (active) EditorGreen else EditorMuted, fontSize = 11.sp, modifier = Modifier.padding(end = 3.dp).then(Modifier))
                        IconButton(onClick = { activePath = document.file.absolutePath }, modifier = Modifier.size(25.dp)) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = "Activate ${document.file.name}", tint = if (active) EditorGreen else EditorMuted, modifier = Modifier.size(14.dp))
                        }
                        IconButton(onClick = { requestClose(document) }, modifier = Modifier.size(25.dp)) {
                            Icon(Icons.Filled.Close, contentDescription = "Close ${document.file.name}", tint = EditorMuted, modifier = Modifier.size(14.dp))
                        }
                    }
                }
                IconButton(onClick = { showOpenDialog = true }, modifier = Modifier.size(32.dp)) { Icon(Icons.Filled.Add, contentDescription = "Open another file", tint = EditorGreen) }
            }

            if (showFindPanel) {
                Card(colors = CardDefaults.cardColors(containerColor = EditorSurface), shape = RoundedCornerShape(12.dp)) {
                    Column(Modifier.padding(9.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        OutlinedTextField(value = findText, onValueChange = { findText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Find text or regular expression") })
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Checkbox(checked = regexEnabled, onCheckedChange = { regexEnabled = it })
                            Text("Regex", color = EditorMuted, fontSize = 11.sp)
                            Checkbox(checked = matchCase, onCheckedChange = { matchCase = it })
                            Text("Match case", color = EditorMuted, fontSize = 11.sp)
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(5.dp)) {
                            Button(onClick = { activeDocument?.let { findMatch(it, findText, regexEnabled, matchCase, false, messageSetter = { message = it }) } }, colors = ButtonDefaults.buttonColors(containerColor = EditorGreen, contentColor = Color(0xFF062012))) { Text("Next", fontSize = 11.sp) }
                            OutlinedButton(onClick = { activeDocument?.let { findMatch(it, findText, regexEnabled, matchCase, true, messageSetter = { message = it }) } }) { Text("Previous", fontSize = 11.sp) }
                            OutlinedButton(onClick = { showReplace = !showReplace }) { Text("Replace", fontSize = 11.sp) }
                            TextButton(onClick = { showFindPanel = false; showReplace = false }) { Text("Close", color = EditorMuted, fontSize = 11.sp) }
                        }
                        if (showReplace) {
                            OutlinedTextField(value = replaceText, onValueChange = { replaceText = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, label = { Text("Replace with") })
                            Button(onClick = { activeDocument?.let { replaceAllMatches(it, findText, replaceText, regexEnabled, matchCase, messageSetter = { message = it }) } }, colors = ButtonDefaults.buttonColors(containerColor = EditorGreen, contentColor = Color(0xFF062012))) { Text("Replace all") }
                        }
                    }
                }
            }

            if (message != null) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(message.orEmpty(), color = EditorGreen, fontSize = 10.sp, modifier = Modifier.weight(1f))
                    TextButton(onClick = { message = null }) { Text("Dismiss", color = EditorMuted, fontSize = 10.sp) }
                }
            }

            if (activeDocument == null && isLoadingInitialFile) {
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(color = EditorGreen)
                        Text("Loading file safely…", color = EditorMuted, fontSize = 12.sp)
                    }
                }
            }

            if (activeDocument != null) {
                CodeEditorSurface(document = activeDocument, onMessage = { message = it }, modifier = Modifier.weight(1f).fillMaxWidth())
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text(activeDocument.file.extension.uppercase(Locale.ROOT).ifBlank { "TEXT" } + " • UTF-8", color = EditorMuted, fontSize = 10.sp)
                    Text(
                        if (activeDocument.content.length > SYNTAX_HIGHLIGHT_MAX_CHARS) {
                            "Large-file mode • ${activeDocument.content.length} chars"
                        } else {
                            "Ln ${activeDocument.content.substring(0, activeDocument.fieldValue.selection.start.coerceIn(0, activeDocument.content.length)).count { it == '\\n' } + 1}  Col ${columnForOffset(activeDocument.content, activeDocument.fieldValue.selection.start)}  •  ${activeDocument.content.count { it == '\\n' } + 1} lines"
                        },
                        color = EditorMuted,
                        fontSize = 10.sp
                    )
                }
                if (activeDocument.isDirty) Text("Unsaved changes", color = Color(0xFFFFD180), fontSize = 10.sp)
            }
        }
    }

    if (showOpenDialog) {
        AlertDialog(
            onDismissRequest = { showOpenDialog = false },
            title = { Text("Open text file in workspace") },
            text = {
                if (isLoadingCandidates) {
                    Column(Modifier.fillMaxWidth().height(180.dp), horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center) {
                        CircularProgressIndicator(color = EditorGreen)
                        Text("Indexing workspace files…", color = EditorMuted, fontSize = 12.sp)
                    }
                } else if (candidateFiles.isEmpty()) Text("No supported text files were found.")
                else LazyColumn(Modifier.height(360.dp)) {
                    items(candidateFiles, key = { it.absolutePath }) { file ->
                        TextButton(onClick = { openDocument(file) }, modifier = Modifier.fillMaxWidth()) {
                            Column(Modifier.fillMaxWidth()) {
                                Text(file.name, color = Color.White, maxLines = 1)
                                Text(file.relativeTo(root).invariantSeparatorsPath, color = EditorMuted, fontSize = 10.sp, maxLines = 1)
                            }
                        }
                    }
                }
            },
            confirmButton = { TextButton(onClick = { showOpenDialog = false }) { Text("Close", color = EditorGreen) } },
            containerColor = EditorSurface
        )
    }

    if (showGoToLine) {
        AlertDialog(
            onDismissRequest = { showGoToLine = false },
            title = { Text("Go to line") },
            text = { OutlinedTextField(value = goToLineText, onValueChange = { goToLineText = it.filter(Char::isDigit).take(8) }, singleLine = true, label = { Text("Line number") }) },
            confirmButton = {
                TextButton(onClick = {
                    activeDocument?.let { doc ->
                        val line = goToLineText.toIntOrNull() ?: 1
                        val offset = offsetForLine(doc.content, line)
                        doc.fieldValue = TextFieldValue(doc.content, selection = TextRange(offset))
                        message = "Moved to line ${line.coerceAtLeast(1)}"
                    }
                    showGoToLine = false
                }) { Text("Go", color = EditorGreen) }
            },
            dismissButton = { TextButton(onClick = { showGoToLine = false }) { Text("Cancel") } },
            containerColor = EditorSurface
        )
    }

    if (showCloseDialog) {
        val pending = documents.firstOrNull { it.file.absolutePath == pendingClosePath }
        AlertDialog(
            onDismissRequest = { showCloseDialog = false; pendingClosePath = null },
            title = { Text("Unsaved changes") },
            text = { Text("Save changes to ${pending?.file?.name ?: "this file"} before closing?") },
            confirmButton = {
                TextButton(onClick = {
                    scope.launch {
                        if (pending != null && saveDocument(pending)) closeDocument(pending)
                        showCloseDialog = false
                        pendingClosePath = null
                    }
                }) { Text("Save & close", color = EditorGreen) }
            },
            dismissButton = {
                Row {
                    TextButton(onClick = { pending?.let { closeDocument(it) }; showCloseDialog = false; pendingClosePath = null }) { Text("Discard", color = Color(0xFFFF8A80)) }
                    TextButton(onClick = { showCloseDialog = false; pendingClosePath = null }) { Text("Cancel") }
                }
            },
            containerColor = EditorSurface
        )
    }
}

@Composable
private fun CodeEditorSurface(document: EditorDocument, onMessage: (String) -> Unit, modifier: Modifier = Modifier) {
    val verticalState = rememberScrollState()
    val horizontalState = rememberScrollState()
    val gutterState = rememberLazyListState()
    val density = LocalDensity.current
    val lineHeightPx = with(density) { 19.sp.toPx() }
    val largeFileMode = document.content.length > SYNTAX_HIGHLIGHT_MAX_CHARS
    val syntax = remember(document.file.extension.lowercase(Locale.ROOT), largeFileMode) {
        if (largeFileMode) VisualTransformation.None else CodeSyntaxTransformation(document.file.extension)
    }
    val lineCount = if (largeFileMode) 1 else document.content.count { it == '\n' } + 1

    LaunchedEffect(verticalState.value, lineCount, largeFileMode) {
        if (lineCount > 0) {
            val firstVisibleLine = (verticalState.value / lineHeightPx).toInt().coerceIn(0, lineCount - 1)
            gutterState.scrollToItem(firstVisibleLine)
        }
    }

    Card(modifier, colors = CardDefaults.cardColors(containerColor = Color(0xFF0C120E)), shape = RoundedCornerShape(12.dp)) {
        Row(Modifier.fillMaxSize().padding(top = 10.dp, bottom = 10.dp, end = 8.dp)) {
            if (!largeFileMode) {
                LazyColumn(
                    state = gutterState,
                    userScrollEnabled = false,
                    modifier = Modifier.width(42.dp).fillMaxHeight().padding(end = 7.dp),
                    horizontalAlignment = Alignment.End
                ) {
                    items(lineCount) { index ->
                        Text((index + 1).toString(), color = Color(0xFF607467), fontFamily = FontFamily.Monospace, fontSize = 11.sp, lineHeight = 19.sp)
                    }
                }
            }
            BasicTextField(
                value = document.fieldValue,
                onValueChange = { next ->
                    val autoIndented = applyAutoIndent(document.content, next, document.file.extension)
                    val finalValue = autoIndented ?: next
                    if (finalValue.text != document.content) {
                        pushUndo(document, coalesce = true)
                        document.content = finalValue.text
                    }
                    document.fieldValue = finalValue
                },
                modifier = Modifier.weight(1f).fillMaxHeight().verticalScroll(verticalState).horizontalScroll(horizontalState),
                textStyle = TextStyle(color = Color(0xFFE0EDE4), fontFamily = FontFamily.Monospace, fontSize = 12.sp, lineHeight = 19.sp),
                cursorBrush = SolidColor(EditorGreen),
                visualTransformation = syntax,
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Default),
                decorationBox = { inner ->
                    Box(Modifier.fillMaxSize()) {
                        if (document.content.isEmpty()) Text("Start editing…", color = EditorMuted, fontFamily = FontFamily.Monospace, fontSize = 12.sp)
                        inner()
                    }
                }
            )
        }
    }
}

private class CodeSyntaxTransformation(private val extension: String) : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val source = text.text
        val builder = AnnotatedString.Builder()
        builder.append(source)

        fun paint(pattern: Regex, color: Color, bold: Boolean = false) {
            pattern.findAll(source).forEach { match ->
                if (match.range.first >= 0 && match.range.last + 1 <= source.length) {
                    builder.addStyle(SpanStyle(color = color, fontWeight = if (bold) FontWeight.Bold else FontWeight.Normal), match.range.first, match.range.last + 1)
                }
            }
        }

        val ext = extension.lowercase(Locale.ROOT)
        when (ext) {
            "xml" -> {
                paint(Regex("<!--[\\s\\S]*?-->"), Color(0xFF789080))
                paint(Regex("</?[A-Za-z_][A-Za-z0-9_.:-]*"), Color(0xFF75DCA0), true)
                paint(Regex("\\b[A-Za-z_:][A-Za-z0-9_.:-]*(?=\\s*=)"), Color(0xFF9CC8F5))
                paint(Regex("\"[^\"]*\"|'[^']*'"), Color(0xFFE7C887))
                paint(Regex("&[A-Za-z0-9#]+;"), Color(0xFFC5A4F5))
            }
            "smali" -> {
                paint(Regex("(?m)#.*$"), Color(0xFF789080))
                paint(Regex("\"(?:\\\\.|[^\"])*\""), Color(0xFFE7C887))
                paint(Regex("(?m)^\\s*\\.[A-Za-z0-9_-]+"), Color(0xFF75DCA0), true)
                paint(Regex("\\b[vp][0-9]+\\b"), Color(0xFF9CC8F5))
                paint(Regex("\\b(?:invoke-[A-Za-z/-]+|move(?:-result(?:-wide|-object)?|-exception)?|const(?:-string|-class|-wide)?|return(?:-void|-wide|-object)?|if-[A-Za-z-]+|goto|new-instance|iget(?:-object)?|iput(?:-object)?|sget(?:-object)?|sput(?:-object)?|check-cast|instance-of)\\b"), Color(0xFFC5A4F5), true)
                paint(Regex(":[\$A-Za-z0-9_.$-]+"), Color(0xFFFFC078))
            }
            "json" -> {
                paint(Regex("\"(?:\\\\.|[^\"])*\"(?=\\s*:)" ), Color(0xFF9CC8F5), true)
                paint(Regex("\"(?:\\\\.|[^\"])*\""), Color(0xFFE7C887))
                paint(Regex("\\b(?:true|false|null)\\b"), Color(0xFFC5A4F5), true)
                paint(Regex("-?\\b\\d+(?:\\.\\d+)?(?:[eE][+-]?\\d+)?\\b"), Color(0xFFFFC078))
            }
            else -> {
                paint(Regex("/\\*[\\s\\S]*?\\*/|(?m)//.*$|(?m)#.*$"), Color(0xFF789080))
                paint(Regex("\"(?:\\\\.|[^\"])*\"|'(?:\\\\.|[^'])*'"), Color(0xFFE7C887))
                paint(Regex("\\b(?:class|object|fun|val|var|return|if|else|when|for|while|public|private|protected|static|final|new|this|null|true|false|package|import|extends|implements)\\b"), Color(0xFFC5A4F5), true)
                paint(Regex("\\b[0-9]+(?:\\.[0-9]+)?\\b"), Color(0xFFFFC078))
            }
        }
        return TransformedText(builder.toAnnotatedString(), OffsetMapping.Identity)
    }
}

private fun readEditorFile(file: File): String = runCatching {
    require(file.isFile) { "Selected path is not a file." }
    require(file.length() <= EDITOR_MAX_BYTES) { "File exceeds the 1 MB editable-file limit." }
    file.inputStream().bufferedReader(Charsets.UTF_8).use { it.readText() }
}.getOrElse { "Unable to read this file: ${it.message ?: "Unknown error"}" }

private fun isEditorFile(file: File): Boolean = file.extension.lowercase(Locale.ROOT) in setOf(
    "xml", "smali", "json", "txt", "properties", "yaml", "yml", "java", "kt", "kts", "js", "ts", "html", "htm", "css", "scss", "md", "gradle", "cfg", "ini", "pro", "csv", "sh", "toml", "xml"
)

private fun pushUndo(document: EditorDocument, coalesce: Boolean = false) {
    val now = android.os.SystemClock.elapsedRealtime()
    // Snapshotting the whole document for every key causes quadratic memory growth.
    if (coalesce && now - document.lastUndoSnapshotAtMs < 750L) return

    document.undo.add(document.content)
    document.lastUndoSnapshotAtMs = now
    while (document.undo.size > 8) document.undo.removeAt(0)
    document.redo.clear()
}

private fun currentRegex(pattern: String, regexEnabled: Boolean, matchCase: Boolean): Regex? {
    if (pattern.isEmpty() || pattern.length > 256) return null
    return runCatching {
        Regex(if (regexEnabled) pattern else Regex.escape(pattern), if (matchCase) emptySet() else setOf(RegexOption.IGNORE_CASE))
    }.getOrNull()
}

private fun findMatch(document: EditorDocument, pattern: String, regexEnabled: Boolean, matchCase: Boolean, previous: Boolean, messageSetter: (String) -> Unit) {
    if (regexEnabled && document.content.length > SYNTAX_HIGHLIGHT_MAX_CHARS) {
        messageSetter("Regex search is disabled in large-file mode; use plain text search.")
        return
    }
    val regex = currentRegex(pattern, regexEnabled, matchCase)
    if (regex == null) {
        messageSetter(if (pattern.isEmpty()) "Enter text to find" else "Invalid regular expression")
        return
    }
    val cursor = document.fieldValue.selection.start.coerceIn(0, document.content.length)
    val match = if (previous) {
        regex.findAll(document.content).lastOrNull { it.range.first < cursor }
            ?: regex.findAll(document.content).lastOrNull()
    } else {
        regex.find(document.content, document.fieldValue.selection.end.coerceIn(0, document.content.length))
            ?: regex.find(document.content)
    }
    if (match == null) messageSetter("No match found") else {
        document.fieldValue = TextFieldValue(document.content, selection = TextRange(match.range.first, match.range.last + 1))
        messageSetter("Match at line ${document.content.substring(0, match.range.first).count { it == '\n' } + 1}")
    }
}

private fun replaceAllMatches(document: EditorDocument, pattern: String, replacement: String, regexEnabled: Boolean, matchCase: Boolean, messageSetter: (String) -> Unit) {
    if (regexEnabled && document.content.length > SYNTAX_HIGHLIGHT_MAX_CHARS) {
        messageSetter("Regex replacement is disabled in large-file mode; use plain text replacement.")
        return
    }
    val regex = currentRegex(pattern, regexEnabled, matchCase)
    if (regex == null) {
        messageSetter(if (pattern.isEmpty()) "Enter text to replace" else "Invalid regular expression")
        return
    }
    runCatching {
        val count = regex.findAll(document.content).count()
        if (count > 0) {
            val updated = regex.replace(document.content, replacement)
            pushUndo(document)
            document.content = updated
            document.fieldValue = TextFieldValue(updated)
        }
        messageSetter("Replaced $count occurrence(s)")
    }.onFailure { messageSetter("Replace failed: ${it.message}") }
}


private fun lineStartOffset(text: String, offset: Int): Int {
    val safeOffset = offset.coerceIn(0, text.length)
    return if (safeOffset == 0) 0 else text.lastIndexOf('\n', safeOffset - 1) + 1
}

private fun columnForOffset(text: String, offset: Int): Int {
    val safeOffset = offset.coerceIn(0, text.length)
    return safeOffset - lineStartOffset(text, safeOffset) + 1
}

private fun offsetForLine(text: String, requestedLine: Int): Int {
    val target = requestedLine.coerceAtLeast(1)
    if (target == 1) return 0
    var line = 1
    text.forEachIndexed { index, character ->
        if (character == '\n') {
            line++
            if (line == target) return index + 1
        }
    }
    return text.length
}

private fun applyAutoIndent(previous: String, next: TextFieldValue, extension: String): TextFieldValue? {
    if (next.text.length != previous.length + 1) return null
    val cursor = next.selection.start
    if (cursor <= 0 || cursor > next.text.length || next.text[cursor - 1] != '\n') return null
    val insertion = cursor - 1
    val lineStart = lineStartOffset(previous, insertion)
    val currentLine = previous.substring(lineStart, insertion.coerceAtMost(previous.length))
    val indent = currentLine.takeWhile { it == ' ' || it == '\t' }
    val trimmed = currentLine.trimEnd()
    val extraIndent = when (extension.lowercase(Locale.ROOT)) {
        "xml" -> if (trimmed.startsWith("<") && !trimmed.startsWith("</") && !trimmed.endsWith("/>") && !trimmed.endsWith("?>") && !trimmed.startsWith("<!--")) "    " else ""
        "smali", "kt", "kts", "java", "js", "ts", "css", "scss" -> if (trimmed.endsWith("{") || trimmed.endsWith("(")) "    " else ""
        else -> ""
    }
    val added = indent + extraIndent
    if (added.isEmpty()) return null
    val updated = next.text.substring(0, cursor) + added + next.text.substring(cursor)
    return TextFieldValue(updated, selection = TextRange(cursor + added.length))
}

private fun duplicateCurrentLine(document: EditorDocument) {
    val cursor = document.fieldValue.selection.start.coerceIn(0, document.content.length)
    val start = lineStartOffset(document.content, cursor)
    val end = document.content.indexOf('\n', cursor).let { if (it < 0) document.content.length else it }
    val line = document.content.substring(start, end)
    val insertion = if (end < document.content.length) end + 1 else end
    val updated = document.content.substring(0, insertion) + line + "\n" + document.content.substring(insertion)
    pushUndo(document)
    document.content = updated
    document.fieldValue = TextFieldValue(updated, selection = TextRange(insertion + line.length))
}

private fun toggleCurrentLineComment(document: EditorDocument) {
    val cursor = document.fieldValue.selection.start.coerceIn(0, document.content.length)
    val start = lineStartOffset(document.content, cursor)
    val end = document.content.indexOf('\n', cursor).let { if (it < 0) document.content.length else it }
    val line = document.content.substring(start, end)
    val ext = document.file.extension.lowercase(Locale.ROOT)
    val prefix = if (ext == "xml") "<!-- " else if (ext == "smali" || ext in setOf("yaml", "yml", "sh", "py")) "# " else "// "
    val suffix = if (ext == "xml") " -->" else ""
    val updatedLine = if (line.trimStart().startsWith(prefix.trim()) || (ext == "xml" && line.trimStart().startsWith("<!--"))) {
        line.replaceFirst(Regex("^\\s*${Regex.escape(prefix)}"), "").removeSuffix(suffix)
    } else prefix + line + suffix
    val updated = document.content.substring(0, start) + updatedLine + document.content.substring(end)
    pushUndo(document)
    document.content = updated
    document.fieldValue = TextFieldValue(updated, selection = TextRange((start + updatedLine.length).coerceAtMost(updated.length)))
}

private fun prettyPrintXml(source: String): String {
    val parser = Xml.newPullParser()
    parser.setInput(StringReader(source))
    val writer = StringWriter()
    val serializer = Xml.newSerializer()
    serializer.setOutput(writer)
    serializer.setFeature("http://xmlpull.org/v1/doc/features.html#indent-output", true)
    serializer.startDocument("UTF-8", null)
    var event = parser.eventType
    while (event != XmlPullParser.END_DOCUMENT) {
        when (event) {
            XmlPullParser.START_TAG -> {
                val depth = parser.depth
                for (index in 0 until parser.getNamespaceCount(depth)) {
                    serializer.setPrefix(parser.getNamespacePrefix(index) ?: "", parser.getNamespaceUri(index) ?: "")
                }
                serializer.startTag(parser.namespace, parser.name)
                for (index in 0 until parser.attributeCount) {
                    serializer.attribute(parser.getAttributeNamespace(index), parser.getAttributeName(index), parser.getAttributeValue(index))
                }
            }
            XmlPullParser.END_TAG -> serializer.endTag(parser.namespace, parser.name)
            XmlPullParser.TEXT -> serializer.text(parser.text)
            XmlPullParser.CDSECT -> serializer.cdsect(parser.text)
            XmlPullParser.COMMENT -> serializer.comment(parser.text)
            XmlPullParser.PROCESSING_INSTRUCTION -> serializer.processingInstruction(parser.text)
            XmlPullParser.DOCDECL -> serializer.docdecl(parser.text)
        }
        event = parser.nextToken()
    }
    serializer.endDocument()
    return writer.toString()
}
