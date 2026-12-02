Rebuild the timeline to the reference's **measured** geometry.

The current timeline was written from a guess: 64 dp rows, 6 dp corner radius, 4 dp gutters,
one accent colour for every clip. All four are wrong. `docs/analysis/timeline.md` holds the
shipped values, read out of the reference's `dimens.xml` and `colors.xml`. Build to that
table exactly.

**Do not run Gradle here.** GitHub Actions is the build.

## Values to use — no inventing

Put these in `:core:ui` as a `TimelineTokens` object, so every number below has one home and
a comment naming the resource it came from:

```
pixelsPerSecond       40.dp    // timeline3_pixelsPerSecond, the default zoom
layerRowHeight        36.dp    // timeline_layer_item_height
timescaleHeight       20.dp    // timeline_timescale_height
playheadContainer     18.dp    // timeline_play_head_container_height
clipCornerRadius       4.dp    // timeline3_itemCornerRadius
clipBorderInset        2.dp    // timeline3_itemBorderInset
trimHandleWidth        9.dp    // timeline_item_trimming_handle_width
itemPadding            3.dp    // timeline_item_padding
rowGap                 0.dp    // timeline_item_v_spacing
clipGap                0.dp    // timeline_item_h_spacing
touchSlop              8.dp    // timeline3_touchSlop
autoScrollMargin      60.dp    // timeline3_autoScrollMarginLeft/Right
dragPreviewMaxWidth  180.dp    // timeline3_dragItemMaxWidth
thumbMaxWidth        100.dp    // timeline3_primaryMaxThumbWidth
timeReadoutHeight     18.dp    // timeline_view_time_area_height
transitionButtonLarge 34.dp
transitionButtonSmall 20.dp
iframeMarkW            6.dp
iframeMarkH            4.dp
layerTextSize         11.sp    // timeline_layer_display_text_size
layerIconSize         18.dp    // timeline_layer_icon_size
```

Colours:

```
timelineBg         #1F212A
rowEven            #252730
rowOdd             #1E212A
rulerMarks         #363346
rulerNumbers       #4C4762
transitionArea     #664A90E2     // translucent blue
transitionBorder   #33FFFFFF
textLayer          #E4BD1E       // layer_text
stickerLayer       #DF4035       // layer_sticker
handwritingLayer   #E07304       // layer_handwriting
effectLayer        #00A6F7       // layer_effect
groupLayer         #88C53F       // layer_group
audioMusic         #07A499       // audioclip_music_bg
audioVoice         #6843D3       // audioclip_voicerec_bg
audioOther         #929293       // audioclip_other_bg
```

## What changes, concretely

1. **Rows are 36 dp, not 64.** Do not compensate with padding elsewhere; the density is the
   point. Seven rows should fit above the tool tray on a 1080p phone.
2. **No gaps between rows, and no gaps between clips.** The current 4 dp gutters go away.
   Vertical separation comes from alternating the row background between `rowEven` and
   `rowOdd` — that is how the reference does it.
3. **Radius 4 dp, border inset 2 dp.** A 2 dp inset means the clip's content is inset from
   the block edge; the selection border sits inside that inset, not outside.
4. **Colour per clip kind**, from the table — text yellow, sticker red, handwriting orange,
   effect blue, music teal, voice violet. Video clips use `rowEven` lightened by 8% so they
   read as "the main track".
5. **Trim handles are 9 dp wide**, drawn as two vertical bars with 3 dp of lightening at each
   end of a selected clip. Tap target is larger than the visual: 24 dp via
   `Modifier.minimumInteractiveComponentSize()` is too big for a 36 dp row, so use a 20 dp
   `pointerInput` hit area clipped to the row.
6. **The ruler is 20 dp** with marks in `rulerMarks` and numbers in `rulerNumbers` at 9 sp.
   Ticks every second; labels every 5 seconds as the reference's timescale does.
7. **The playhead container is 18 dp** tall and sits above the rows, with the line drawn in
   the accent colour running down through the rows.
8. **Auto-scroll margin 60 dp**: while dragging a clip or the playhead near an edge, scroll
   at up to 600 dp/s proportional to how far past the margin the finger is.
9. **Touch slop 8 dp** before a gesture counts as a drag rather than a tap.

## Keep what already works

Clip dragging (`MoveClip`), trim-by-edge-drag, the playhead snap, pinch zoom between 20 and
400 px/s, and the rotation handling stay as they are. This milestone changes the **visual
geometry and colour**, not the interactions.

## Gate

Code reads correctly. Commit:

```
feat(timeline): build the timeline to the measured reference geometry
```

In the body, list which of the previous values you replaced and with what.
