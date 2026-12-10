# DroidForge Stage 5.1 — Device Storage Browser (v0.5.1)

## Purpose
Provide a user-granted device-storage browser while retaining the existing private project library as a separate workspace.

## Added
- Android Storage Access Framework folder-tree picker.
- Persistable read/write folder permission where the provider supports it.
- DeviceStorageScreen with folder navigation and breadcrumbs.
- Current-folder search, APK/Text/XML/Smali/Image/Archive filters, and Name/Size/Modified sorting.
- Direct opening of APK documents in the existing APK decoder.
- Import of selected external files into the current private workspace directory.
- File details and refresh/change-location actions.
- Clear empty-library state and auto-dismiss status messages.

## Privacy and Android storage model
DroidForge does not request broad all-files access. The user chooses a folder through ACTION_OPEN_DOCUMENT_TREE. Access is limited to the selected tree and its descendants, subject to Android and document-provider restrictions. The private decoded-project library remains under app-private `filesDir/decoded-apks`.

Some protected locations (notably Android/data and Android/obb on modern Android versions) may be blocked by the operating system.

## Validation required
- Build with GitHub Actions.
- Choose internal shared storage or Downloads and verify child-folder navigation.
- Reopen app and verify the saved folder permission.
- Open an APK directly from the device browser.
- Import XML/text/image files into the private workspace.
- Revoke folder access in Android settings and verify the recovery message / choose-folder action.
