# DroidForge Stage 4 — Professional Code Editor

Version: 0.4.0

## Included in this update

- Multi-file editor tabs; unsaved documents remain in memory while switching tabs.
- Open another supported text file directly from the decoded workspace.
- Syntax colouring for XML, Smali, JSON and common programming/configuration text.
- Line-number gutter and current line / column status information.
- Find next and previous match.
- Case-sensitive or case-insensitive search.
- Regular-expression search and replace-all.
- Go to line.
- Undo and redo history per open document.
- Automatic indentation when inserting a newline in XML and common brace-based languages.
- Duplicate current line.
- Toggle line comment for XML, Smali, shell/YAML and common C-style languages.
- XML formatting using Android's XML Pull Parser and Serializer.
- Save, unsaved-change indicators and save/discard/cancel close handling for each tab.
- Editor text limit increased from 2 MB to 5 MB per file.
- Existing Stage 2 decoder and Stage 3 workspace are retained.

## Current editor boundaries

- Syntax colouring is lightweight regex-based highlighting, not a full language server.
- No code completion, symbol navigation, semantic diagnostics, refactoring or debugger.
- XML formatting reserializes XML and can normalize whitespace or namespace presentation; review the result and use Undo if needed.
- The 5 MB limit remains; large-file streaming and incremental parsing are future work.
- Smali is editable as text, but DEX disassembly, Smali validation and Smali assembly are not implemented by this stage.
- Binary files such as DEX, PNG and `resources.arsc` are not editable in the text editor.
- No APK rebuild, alignment or signing is included in Stage 4.

## Safety

The editor writes only to the decoded APK workspace in DroidForge's app-private storage. It does not modify the original APK selected by the user. Save changes only to APKs and files you own or are authorised to modify. Keep an unmodified source APK and review XML formatting changes before proceeding to a future rebuild stage.
