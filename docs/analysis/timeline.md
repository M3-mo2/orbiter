# The timeline, as the reference actually builds it

Recovered by `apktool d` on KineMaster 6.0.3 and read out of `res/values/dimens.xml` and
`res/values/colors.xml`. Every number below is the shipped value, not an estimate.

## Geometry

| what | value | resource |
|---|---|---|
| default zoom | **40 dp per second** | `timeline3_pixelsPerSecond` |
| layer row height | **36 dp** | `timeline_layer_item_height` |
| time scale strip | **20 dp** | `timeline_timescale_height` |
| playhead container | **18 dp** | `timeline_play_head_container_height` |
| clip corner radius | **4 dp** | `timeline3_itemCornerRadius` |
| clip border inset | **2 dp** | `timeline3_itemBorderInset` |
| trim handle width | **9 dp** | `timeline_item_trimming_handle_width` |
| item padding | **3 dp** | `timeline_item_padding` |
| horizontal gap between clips | **0 dp** | `timeline_item_h_spacing` |
| vertical gap between rows | **0 dp** | `timeline_item_v_spacing` |
| touch slop | **8 dp** | `timeline3_touchSlop` |
| auto-scroll margin | **60 dp** each side | `timeline3_autoScrollMarginLeft/Right` |
| drag preview max width | **180 dp** | `timeline3_dragItemMaxWidth` |
| primary thumb max width | **100 dp** | `timeline3_primaryMaxThumbWidth` |
| time readout height | **18 dp** | `timeline_view_time_area_height` |
| transition button | 34 dp large / 20 dp small | `timeline_transition_button_large_size` |
| I-frame marker | 6 × 4 dp | `timeline_iframe_mark_width/height` |
| layer label text | 11 dp | `timeline_layer_display_text_size` |
| layer icon | 18 dp | `timeline_layer_icon_size` |

Two of these are decisions, not trivia:

- **The rows have no gaps.** Clips butt against each other vertically; the separation you
  see comes from the alternating row *background*, not from spacing.
- **The rows are 36 dp, not 64.** The timeline is dense — a phone shows six or seven rows
  at once, and the preview gets the rest of the height.

## Colours

| role | value | resource |
|---|---|---|
| timeline background | `#1F212A` | `timeline_bg_color` |
| even row | `#252730` | `timeline_track_even_bg` |
| odd row | `#1E212A` | `timeline_track_odd_bg` |
| ruler tick marks | `#363346` | `timeline_scale_marks` |
| ruler numbers | `#4C4762` | `timeline_scale_numbers` |
| transition area | `#664A90E2` (translucent blue) | `timeline_transition_area` |
| transition border | `#33FFFFFF` | `timeline_transition_area_border` |

Layer kind colours — each kind has its own, and they are how a user reads the timeline at a
glance:

| kind | value | resource |
|---|---|---|
| text | `#E4BD1E` yellow | `layer_text` |
| sticker | `#DF4035` red | `layer_sticker` |
| handwriting | `#E07304` orange | `layer_handwriting` |
| effect | `#00A6F7` blue | `layer_effect` |
| layer group | `#88C53F` green | `layer_group` |
| audio, music | `#07A499` teal | `audioclip_music_bg` |
| audio, voice recording | `#6843D3` violet | `audioclip_voicerec_bg` |
| audio, other | `#929293` grey | `audioclip_other_bg` |

## Consequences for ORBITER

The first editor pass used 64 dp rows, a 6 dp radius, 4 dp gutters and a single accent
colour for every clip. All four are wrong against the evidence above. The rebuilt
timeline uses the table values, alternates the row background instead of spacing rows, and
colours each clip by its kind.
