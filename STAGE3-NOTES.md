# DroidForge Stage 3 — Advanced Workspace & Text Editor

Version: 0.3.0

## Included in this update

- Dedicated decoded-project workspace screen.
- Folder navigation and relative paths.
- Recursive filename/path search.
- File-type filters: all, text, XML, Smali, images, archives and binary.
- Sorting by name, size and modified time.
- Multi-selection using checkboxes or long press.
- Copy, cut, paste, rename and delete within the app-private decoded workspace.
- Create folders and blank text files.
- Import files using Android's Storage Access Framework.
- Export an individual file using Android's Create Document flow.
- Bookmarks and recently opened text files.
- File information dialog.
- Basic UTF-8 text editor for supported text extensions, limited to 2 MB per file.
- Find first match, replace all, undo/redo, save and unsaved-change confirmation.
- Original `.droidforge-original` binary XML backups are hidden from normal file listings.

## Important limitations

- This is a file manager and basic text editor milestone, not yet a full professional IDE.
- Syntax highlighting, line numbers, XML tree editing, code completion, structural validation and large-file streaming are not included yet.
- Image preview/editing is not implemented; image files can be managed and inspected through file properties.
- Search currently searches file/folder names and paths. Text-content search across all files is not implemented.
- Copy/cut/paste operations are confined to the decoded workspace.
- Import and export use Android's system document picker.
- APK rebuild, DEX-to-Smali disassembly, Smali assembly, AAPT2 integration, alignment and signing are still future stages.

## Design and source-use note

The uploaded Apktool M decoded archive was reviewed as a functional and UI reference. DroidForge independently implements its Compose workspace and does not copy Apktool M layout XML, code, proprietary assets, bundled executables, keys or application binaries. The uploaded archive's agreement restricts modification, reverse engineering and redistribution of Apktool M itself. Third-party engines must be integrated only after their source, Android compatibility and licences are reviewed.

## Safety

All file operations in this stage operate inside the decoded APK workspace in the app's private storage. Deleting or editing workspace files does not modify the original APK selected by the user. Users should only inspect or modify APKs they own or are authorised to work on.
