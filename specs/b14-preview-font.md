Add the two editing screens the reference has and we do not: fullscreen playback of the project, and
a font picker for text layers.

The reference declares 31 activities of its own. Filtering out commerce, web views and
infrastructure leaves these editing surfaces:

```
HomeScreenActivity      have
ProjectEditorActivity   have
MyProjectListActivity   have
ExportAndShareActivity  have (as a sheet)
PreviewPlayActivity     MISSING — fullscreen playback of the finished project
FontBrowserActivity     MISSING — choosing a font for a text layer
FullScreenInputActivity MISSING — typing a long text layer over the whole screen
CamcorderActivity       MISSING — recording video in-app
UCropActivity           MISSING — cropping a still
SettingsActivity        MISSING
```

This task is the two that are self-contained and needed by work that already exists: text layers
cannot choose a font, and there is no way to watch the project before exporting it.

**Do not run Gradle.** Own `feature:editor` and `app`'s navigation. Do not touch `core/media` — a
parallel run is in that directory.

## 1. `PreviewPlayScreen`

A fullscreen surface that plays the whole project from the start, with:

- tap anywhere to toggle play and pause
- a thin progress bar along the bottom that fades out after two seconds of no input
- a back action in the top-left, also fading
- landscape by default, with the video letterboxed to the project aspect ratio
- **no** timeline, no tools, nothing else — the reference's `PreviewPlayActivity` is a viewer

It reuses `TimelinePlaylistFactory` exactly as the editor does, so the preview and this screen
cannot disagree. Build the playlist once and pass it in; do not duplicate the factory logic.

## 2. `FontBrowser`

The reference has `FontBrowserActivity`; text layers need it. **Its layout is measured, not
guessed** — `res/layout/activity_font_browser.xml`:

```
ConstraintLayout background  #131516      (km5_dg6)
  Toolbar          fill × 45dp  background #BF000000
  RecyclerView     width 150dp, below toolbar, full height, background #282B31  (km5_dg2)
                    ↑ category column: All / Favorites / Recent and the providers
  Space            width 1dp
  RecyclerView     rest of the width, below toolbar
                    ↑ the fonts, each row set in its own face
```

So it is a **two-column** browser and not a sheet: a category rail 150dp on the left and the font
list to its right, under a 45dp toolbar. Match that.

Behaviour:

- each row shows the font's own name **set in that font**, which is the whole point of a font
  picker
- a search field at the top of the list column
- the current font marked
- choosing one applies it to the selected text layer as one undo step

**Ship only fonts that exist in the app.** Do not list 300 Google fonts and fail to load them. If
the tree has no bundled font assets, then the list is the platform's default families —
`sans-serif`, `serif`, `monospace`, and the named system families that actually resolve — and the
sheet says so. Add a `fontFamily` field to the text layer's model only if it is not already there;
if it is not and adding it needs a Room migration, do the migration.

## Tests

- the preview player builds a playlist identical to the editor's for the same project — assert on
  the item count and start times, not on identity
- the progress bar reflects the position
- the font list contains no family that renders as the fallback — assert the list against the
  families the code resolves, so a name that does not exist cannot be offered
- choosing a font sets the layer's family and is one undo entry
- a text layer's font survives a reopen (the migration if one was needed)

## Gate

Commit:

```
feat(editor): fullscreen playback and a font picker that only offers what renders
```

Body: which fonts are actually available and how the list is derived, and one sentence on what the
preview shares with the editor so they cannot drift.
