Rebuild the Media Browser to the reference's structure and item sizes.

The reference's browser, read from `fragment_mediabrowser_mvp.xml`,
`mediabrowser_topbar.xml` and `item_media_browser_file.xml`:

- a full-screen `RecyclerView` (`mediaListView`) behind everything, with an empty `messageView`
- a **top bar** the full width, `toolbar_height` tall, holding on the left: a **back icon**, a
  **logo icon**, and the **title**; and on the right: a **sorting button**, a **menu icon with an
  indicator**, a **store button**, and a **cancel button**
- each grid item is **120 dp wide by 70 dp tall**, a thumbnail filling it, with a **16 dp**
  favourite icon, a **16 dp** content-type icon, a **16 dp** premium icon, a duration label, and
  a dim overlay used for selection
- grid spacing is **4 dp** (`media_browser_gridview_space`)
- categories are **50 dp** wide in the side strip (`amediabrowser_cat_width`); albums are
  **130 dp** (`amediabrowser_album_width`)

**Do not run Gradle.** Do not inspect dependency jars. Write, commit, finish.

## Deliver

### 1. The top bar

`MediaBrowserTopBar` in `feature:editor`, `toolbar_height` tall, dark:

- left: back arrow, then the ORBITER mark, then the category title
- right: a sort button that opens a small menu (Newest / Oldest / Name), a menu button with a
  dot indicator when a filter is active, and a close button

### 2. The category strip

The reference's ten categories as a horizontally scrolling strip of **50 dp** cells with the
icon above a 9 sp label:

```
Albums · Artists · Music · Folders · Recorded · SFX · Songs · Genres · Short Music · Theme Music
```

Selecting one filters the grid. Only *Folders* and *Recorded* can be populated on this device;
the rest show the reference's empty message `(no tracks to show)` styled as `messageView`
centred — not a blank grid.

### 3. The grid

`LazyVerticalGrid` with cells of exactly **120 × 70 dp** and **4 dp** spacing:

- the thumbnail filling the cell, centre-cropped
- a **16 dp** content-type icon bottom-left (video / image / audio)
- the duration bottom-right at 10 sp
- a dim overlay at 40% black on the selected item, with a 2 dp accent border
- multi-select: tapping toggles; a bottom bar appears with the count and an **Add** action

Video and image items come from `MediaStore`. Audio items appear only under *Recorded*/*Folders*
in a later milestone; for now the audio categories show the empty message.

### 4. Wiring

The browser opens from the **Media Browser** tool in the left strip, as a full-screen surface
above the editor, and closes with the back arrow, the cancel button, or system back. Adding
items inserts them at the playhead in the order they were selected, as one undo step.

### 5. Tests

- the ten category labels are present in the reference's order
- the grid cell size is 120 × 70 dp and the spacing 4 dp — assert the constants that the grid
  uses rather than measuring pixels
- an empty category shows `(no tracks to show)`
- selecting two items then Add inserts two clips in selection order, one undo entry

## Gate

Commit:

```
feat(browser): the reference's media browser — categories, 120x70 grid, multi-select
```

Body: which categories are populated and which show the empty message.
