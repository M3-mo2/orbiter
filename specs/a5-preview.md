Build the preview's chrome: the parts around the picture that make the editor feel whole.

Today our preview is a black rectangle with a play button. The reference's preview,
`project_editor_main_preview.xml`, is a `RoundedFrameLayout` holding a `#ff282a34` container
with five distinct pieces on top of the video.

**Do not run Gradle.** The parent builds.

## The pieces, from the reference

```
container             #ff282a34, rounded
expand button         32dp x 32dp, top corner, icon 24dp
duration spinner      frame 56dp tall on a #ff1e1d28 strip
filter slider         66dp tall, directly above the spinner
watermark             32dp tall
shutter view          full size, #ffffffff, for the capture flash
```

### 1. The expand button

32 dp in the top-right of the preview, a 24 dp icon. Tapping it toggles fullscreen: the
preview grows to fill the window, the timeline and panels hide, and the button becomes a
collapse icon. `isFullscreen` already exists in the state — wire it.

The reference animates this, it does not cut: the preview's bounds animate over 250 ms.

### 2. The duration spinner — the reference's signature

Under the preview, a horizontal strip 56 dp tall on `#1e1d28`, showing the **selected clip's
duration** as a large number the user can drag or fling to change. Dragging right lengthens the
clip (extending or, when the source allows, slowing the reverse), dragging left shortens it.

Implement it as a **horizontal snapping list**: each second is a tick 40 dp apart; the current
value is centred and read out above in `mm:ss.S`. A fling snaps to the nearest 0.1 s. While
dragging, the timeline's clip block updates live.

This is the control a user reaches for constantly; it must be smooth.

### 3. The filter slider

66 dp tall, above the spinner, visible only when the selected clip has an effect: it sets the
effect's intensity (the same value the effects sheet exposes). Hide it when there is no effect
rather than showing a dead slider.

### 4. The shutter

When playback starts from a transition or when the user captures a frame, a white overlay
flashes: alpha 1 → 0 over 180 ms. Add a `CAPTURE` action to the transport row that writes the
current frame to `Pictures/ORBITER` through `PixelCopy` (API 24+) and flashes the shutter.

### 5. Layout above the timeline

The preview area, the spinner strip and the timeline stack as:

```
preview           weight 1, 16:9 inside, letterboxed
spinner strip     56 dp, only when a clip is selected
timeline          weight 1, min 240 dp
```

If both cannot fit, the spinner collapses first — the reference prefers the timeline.

### 6. Tests

- with no clip selected there is no spinner strip
- selecting a clip shows the spinner with that clip's duration
- dragging the spinner past the source length clamps instead of producing a negative duration
- the filter slider appears only for a clip with an effect
- fullscreen hides the timeline and the tool row

## Gate

Commit:

```
feat(preview): the expand control, duration spinner, filter slider and shutter
```

Body: what the preview had, what it has, and which reference element each piece mirrors.
