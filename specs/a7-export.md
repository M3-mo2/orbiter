Export a finished project to the gallery. This is the last missing feature of the app.

**Rules that save you time:**

- **Do not run Gradle.** The parent builds.
- **Do not inspect the Gradle cache, the AAR/JAR files, or dependency jars** to answer API
  questions. If an API is uncertain, use the documented Media3 1.5.1 surface only, and where
  you must guess, isolate the guess behind one function and say so in the commit body.
- Write the files, commit, and finish.

## `:core:media` — `ProjectExporter`

```kotlin
sealed interface ExportState {
    data class Progress(val fraction: Float) : ExportState
    data class Done(val uri: String) : ExportState
    data class Failed(val reason: String) : ExportState
}

class ProjectExporter(private val context: Context) {
    suspend fun export(
        clips: List<Clip>,
        aspectRatio: AspectRatio,
        onState: (ExportState) -> Unit,
    ): Result<String>
}
```

- `androidx.media3.transformer.Transformer` — the supported export path in 1.5.1
- one `EditedMediaItemSequence`; video clips in timeline order, each `MediaItem` carrying its
  `ClippingConfiguration` from the clip's trim range
- `Composition.Builder(sequences)` with
  `Presentation.createForAspectRatio(aspectRatio, Presentation.SCALE_TO_FIT)`
- **no `addGap`** — holes are collapsed and the output is shorter than the timeline; that
  limitation goes in the commit body and in the UI copy
- `Transformer.Listener.onCompleted` → `Done`, `onError` → `Failed` with
  `exportException.message` verbatim
- progress: a `Runnable` posted every 200 ms calling `transformer.getProgress(holder)`
- output to `cacheDir/export-<timestamp>.mp4`, then copy into `MediaStore`:
  `Movies/ORBITER` on API 29+, `WRITE_EXTERNAL_STORAGE` plus the public directory on 21–28.
  Delete the temp file afterwards. Return the `content://` uri.
- cancel must really cancel: `transformer.cancel()`, delete the partial file, and the
  suspend function returns a failure with reason `"Cancelled"`.

## The flow in `feature:editor`

The export button in the top bar currently does nothing.

The reference's own strings for this flow, from its `values/strings.xml` — use these words:

```
export_dialog_title       = "Save and Share"
export_dialog_message     = "Saving..."
export_completed          = "Saved Successfully"
export_cancel             = "Cancel"
export_export             = "Export"
export_est                = "Estimating The Time Remaining..."
export_actual_size        = "%1$.1fMB"
export_bitrate_menu       = "Change bitrate"
export_bitrate_high       = "High"
export_bitrate_low        = "Low"
export_dialog_warning     = "Please do not lock your device or switch"
export_error_msg          = "Cannot export project."
export_dialog_message_stroage_error = "Cannot save because there is not enough storage"
```

So the sheet is titled **Save and Share**, shows **Export** and **Cancel**, a bitrate choice
(**High** / **Low**), a size estimate, and a warning line that the user should not lock the
device or switch apps.

- tap → the sheet: bitrate High / Low, an estimated size, then **Export**
- while running: the title becomes **Saving...**, a determinate bar, the percentage, and
  **Cancel**; the warning line is always visible
- success: **Saved Successfully** with **Open** (`ACTION_VIEW`) and the uri selectable
- failure: `export_error_msg` plus the reason verbatim, and **Copy**
- a project with no clips cannot export: the sheet says so and the button is disabled

Keep the export inside the ViewModel's scope — a foreground service is more machinery than
this milestone needs, and a user who backgrounds the app for a few seconds should not lose the
work, so hold a `WakeLock`? **No** — do not add a WakeLock. Say in the body that a long export
can be interrupted when the app goes to the background, and that a foreground service is the
follow-up.

## Tests

- exporting an empty timeline fails with a clear reason and starts no transform
- the aspect-ratio effect carries the requested ratio
- two exports in the same millisecond cannot collide on a file name
- a cancel before completion returns `Failed("Cancelled")`

An actual transform cannot run on the JVM. Say so.

## Gate

Commit:

```
feat(export): export to the gallery with progress and cancel
```

Body: what is verified, what needs a device, and the collapsed-gaps limitation.
