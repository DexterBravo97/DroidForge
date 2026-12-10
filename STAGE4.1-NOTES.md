# DroidForge v0.4.1 — High Performance Engine

## Changes

### Workspace and file manager
- Directory listing, recursive filename search, filtering and sorting now execute on `Dispatchers.IO`.
- Project file count and expanded size are computed off the UI thread and cached between recompositions.
- Workspace search displays a maximum of 5,000 matching entries to keep the LazyColumn responsive.
- Import/export, copy/paste and recursive deletion now execute on a background dispatcher.

### Professional editor
- Initial file reads and opening additional files now execute on `Dispatchers.IO`.
- The editor's supported-file index is built only when the open-file dialog is opened, on `Dispatchers.IO`.
- Saving now writes to a temporary file on `Dispatchers.IO` before replacing the workspace file.
- Syntax highlighting and line-number generation are disabled above 128 KB; large-file mode uses plain text rendering and a lightweight status label.
- Editable text files are limited to 1 MB. Larger text files remain visible in the workspace but cannot be loaded into the current single-document Compose editor.
- Typing undo snapshots are coalesced (at most one snapshot every 750 ms) and history is capped at eight full-document snapshots.

### Decoder
- Compiled XML decoding is limited to 8 MB per XML entry to reduce temporary memory pressure.
- Resource XML entries larger than 8 MB are extracted unchanged with a warning. An oversized AndroidManifest.xml is rejected with an explicit message.
- Final file statistics are counted without materialising and sorting every extracted file path in memory; only a 500-entry preview is retained in the decode result.

## Why this update

The previous implementation performed recursive directory scans inside Compose `remember` calculations, walked the project repeatedly to render footer statistics, loaded editor files synchronously, applied regex syntax highlighting to the entire document on every edit, and stored a complete document snapshot on every keystroke. Those patterns can stall the main thread and cause memory pressure as decoded projects grow.

## Known limits

- This is an ANR/memory-pressure mitigation update, not a fully virtualised editor.
- A single text file larger than 1 MB is not editable in this version.
- Large-file mode above 128 KB disables syntax highlighting and line-number gutter.
- The editor still keeps the active document text in memory.
- Search across project filenames is capped at 5,000 displayed results.
- APK rebuild, DEX disassembly/assembly, resource-table decoding, alignment and signing are not implemented by this update.

## Verification required

- Run GitHub Actions unit tests and `assembleDebug`.
- Test APKs at increasing sizes on the actual target phone.
- Test a project with many thousands of files.
- Open and edit small, medium and near-limit XML/Smali files.
- Check logcat and Android vitals for remaining ANRs and OutOfMemoryErrors.
