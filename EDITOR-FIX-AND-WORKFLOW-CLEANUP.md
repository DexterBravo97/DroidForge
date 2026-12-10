# DroidForge v0.6.1 Editor Compile Fix + Workflow Cleanup

## Exact failures from logs_131121231863.zip

The build reached `:app:compileDebugKotlin` after Kotlin plugin alignment.

Reported errors:
- `ProfessionalEditorScreen.kt:144` and `:172`: Material3 experimental TopAppBar API opt-in missing.
- `ProfessionalEditorScreen.kt:212`: Sora Editor event subscription call was resolved against an overload requiring the event class parameter.

## Fixes in this archive

1. Import `ExperimentalMaterial3Api`.
2. Add `@OptIn(ExperimentalMaterial3Api::class)` to `ProfessionalEditorScreen`.
3. Call Sora's Java-compatible event API explicitly:
   `subscribeAlways(ContentChangeEvent::class.java) { _ -> isDirty = true }`

The official Sora Editor 0.24.4 event documentation describes `subscribeAlways` as the event subscription API and documents the Java overload taking the event class and callback.

## Workflow cleanup

The companion GitHub workflow removes only obsolete workflow files matching:
- `.github/workflows/import-stage*.yml`
- `.github/workflows/import-performance*.yml`

It preserves:
- `extract-and-build.yml`
- `extract-to-main.yml`
- all other non-import workflows
- the currently running one-time editor-fix workflow

After the successful import, only the two core workflows and this one-time cleanup workflow should remain among the files shown in the user's screenshot. The one-time workflow can be manually deleted after it completes if desired.

## Verification status

- Source archive integrity checked.
- Kotlin source patch checked for the two known compiler errors.
- Workflow YAML parsed.
- No Android Gradle build has been executed in this environment; GitHub Actions must verify compilation.
- No remote repository files are deleted until the user uploads and runs the provided workflow.
