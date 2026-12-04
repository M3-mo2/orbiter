# ORBITER — what is done, what is measured, what is not

Read this before starting anything. Every number here came from a tool, not from memory; the
method is at the bottom so it can be repeated.

## Where this stands

**v0.9.7, published, verified by reading the artifact back:**
`versionCode 907`, `versionName 0.9.7`, `minSdk 21`, four ABIs, 9 dex files, 14,842,748 bytes.
244 tests across nine modules, zero failures.

```
https://github.com/M3-mo2/orbiter/releases/download/v0.9.7/orbiter-v0.9.7.apk
```

**Screens:** 16, against the reference's 31 activities of which 10 are editing surfaces.
Home, project list, create, editor, media browser, clip options, layer menu, font browser,
fullscreen input, crop, preview playback, export, settings, record.

**No control in the app is disabled or apologetic.** That is the state the audit was driving at;
`ClipOption.ANIMATION` was the last row still saying "not built yet" and it now drives a motion.

**What is not done**, in the order it should be picked up:

1. **Export has never run on a device.** Every export test asserts the `Composition` the exporter
   builds; none of them encodes a file, because this host has no codec. This is the largest
   untested surface in the project and the first thing to try on a phone.
2. 21 of the reference's 31 activities are commerce, web views and capability probes, out of
   scope. The 10th editing surface, `PreviewPlay`, is built; `Camcorder` is `ACTION_VIDEO_CAPTURE`
   rather than the reference's own camera, deliberately, and has no in-app preview or retake.
3. Crop is four sliders over a scaled frame, not uCrop's drag rectangle: the editor previews into
   a `SurfaceView` the composable layer cannot see through, so a drag rectangle would move a box
   without cropping anything.
4. 57 animation XMLs in the reference are unexamined beyond the three easing curves used here.

## The reference

KineMaster 6.0.3, decompiled at `/home/zerops/rea/work`.

- **Resources: legible and complete.** 476 colours, 987 styles (35 the app's own), 76 layouts,
  57 animation files, 980 drawables, every string. This is the only source of geometry, colour,
  type and copy used here.
- **Code: obfuscated.** `La/a;`, `Lb/b;`, 110 single-letter packages, zero readable
  `com.kinemaster` classes. It cannot be read, edited or rebuilt into something shippable, and
  the attempt is not worth making. The resources are.

## The three tools

| tool | answers |
|---|---|
| `tools/gen_theme.py` | writes `KineMasterColors.kt` from the APK's `colors.xml`, resolving `@color` aliases, naming anything the reference lacks |
| `tools/measure_editor.py` | measures a rendered screenshot against reference dp and hex, printing OK / not found per measure |
| `HomeScreenshotTest`, `ScreenshotTest` | render any screen to PNG through real Skia, both orientations |

No `/dev/kvm`, no binder on the build host: no emulator, no Redroid. `View.draw(Canvas)` on a
composed `ComposeView` is the only way to see the UI. It works.

## Measured, then fixed

| what | was | reference | now |
|---|---|---|---|
| action bar | 52 dp horizontal, top | **46 dp vertical strip, left** | 46.0 dp, measured |
| options panel | bottom sheet always | 212 dp below preview (portrait), 190 dp right (landscape) | 212.0 dp, measured |
| timeline row | 82 dp | **36 dp** | 36.0 dp, measured |
| duration strip | between preview and timeline | inside the preview container | inside |
| duration strip colour | `#1E1D28` | `#1D1C26` | fixed |
| panel motion | slides up from the bottom | **translates in on X, from the right** | fixed |
| standard easing | a cubic bezier | `fragment_fast_out_extra_slow_in.xml` is a **pathData** | fixed |
| video layers | every clip in **one** track | a lane per overlap | interval partitioning, 9 tests |
| media browser | a plain picker | 120×70 cells, 4 dp gaps, 10 categories | built |
| component shapes | ad hoc per screen | pills 100 dp, fields 14 dp, dialogs 50%, flush snackbar | built |
| home | ad hoc | 132×102 cards, four tabs, an 88 dp guide block | built, measured |

## Things that were labels rather than features

These were found by grepping for a symbol in the production sources, not by looking at a screen.
Each one had a UI, a data field and tests, and did nothing.

| feature | what existed | what was missing |
|---|---|---|
| **video layers** | a lane concept in the timeline | the mapper put every clip with `trackIndex <= 0` into one track, so a second video layer could not exist |
| **audio in the export** | `GainRenderersFactory` on the phone, `AudioFade` with a passing test | `ProjectExporter` passed `Effects(emptyList(), …)` — the audio list was empty, so a project that sounded right exported flat |
| **layers in the export** | text, stickers and handwriting in the preview and the timeline | `grep -c Layer ProjectExporter.kt` returned 0; the signature could not receive them |
| **Opacity, Fade, Layer** | stored fields, handled events, a sheet that exposed one of them | `disabledReason` strings that were wrong about two of the three, and Layer was never broken at all |
| **transitions** | five `TransitionType` values, a picker, a marker on the timeline | the type is referenced nowhere but the sheet, and both the player factory and the exporter contain the word zero times |

The pattern is the same each time: the model, the event and the test all exist, and the last wire
— the one between the state and the thing that produces output — does not. **So the check that
finds these is `grep`, not a render.** For any feature, ask which function produces the user's
output and grep that function for the feature's symbol.

## The audit, complete: twelve findings

Every row was found by counting a symbol in the function that produces the user's output —
`ProjectExporter` for the file, `TimelinePlaylistFactory` for the player — not by looking at a
screen. Eight of the twelve came from `grep`; two came from measuring a render; one from `aapt2`
on a published APK; one from a sweep of every model field against both functions.

| # | feature | what existed | what was missing | state |
|---|---|---|---|---|
| 1 | video layers | lane concept, `trackIndex` | mapper put every clip in one track | fixed |
| 2 | audio in the export | gain in the preview, `AudioFade` | `Effects(emptyList(), …)` | fixed |
| 3 | layers in the export | text, stickers, handwriting | `grep -c Layer ProjectExporter.kt` = 0 | fixed |
| 4 | Opacity / Fade / Layer | fields, events, undo | `disabledReason` strings that were false | fixed |
| 5 | transitions | five kinds, a picker, a marker | nothing reads the kind | fixed — duration + time-varying compositor |
| 6 | speed | field, event, a width change | 0 in the player, 0 in the exporter | fixed — `SpeedChangeEffect` |
| 7 | 25 blend modes | full GLSL, a preview pipeline, no caller | compositor gives one frame per input | removed from the picker |
| 8 | Reverse | field, checkbox, persistence | never read | removed — no reverse decode |
| 9 | Image Fit | setting, dialog, persistence | never read | fixed — selects the `Presentation` layout |
| 10 | the version | `versionCode = 1`, `versionName = "0.1.0"` | derived from nothing | fixed — the tag is the version |
| 11 | project defaults | photo duration, transition default, layer duration | `AddClip` read neither | fixed |
| 12 | the layer's font | `fontFamily`, a picker, a migration | `grep -c fontFamily ProjectExporter.kt` = 0 | fixed |

### The check to run before shipping any feature

```bash
grep -c '<the field the feature sets>' core/media/src/main/java/com/orbiter/core/media/ProjectExporter.kt
grep -c '<the field the feature sets>' core/media/src/main/java/com/orbiter/core/media/TimelinePlaylistFactory.kt
```

Zero in both means the feature is a control that changes a stored value and nothing else. This is
cheaper than a screenshot and finds what a screenshot cannot: a transition marker looks identical
whether or not anything happens underneath it.

A full sweep of every model field against both functions is a dozen lines of Python and found
finding 12 after eleven had already been fixed by hand.

### The two wrong conclusions

Both times, "impossible" was decided by reading class names. `AlphaScale` takes a fixed float and
`OverlayEffect` places a texture — true, and beside the point, because
`VideoCompositorSettings.getOverlaySettings(int inputId, long presentationTimeUs)` is called per
frame with the time. A comment in `Transitions.kt` claimed `Composition` was audio-only; it is in
the transformer jar and takes several sequences.

**So the rule is not "check the API" — it is "build the object and ask it in a unit test."** Reading
signatures is what produced both errors, and a test is the only thing that cannot be talked out of
an answer.

## Final sweep: what is still BOTH-ZERO, and why each one is allowed

The sweep is the one in `dead-feature-audit`. Every remaining field that appears in neither
`ProjectExporter` nor `TimelinePlaylistFactory`:

| field | why it is allowed |
|---|---|
| `Clip.blend` | the picker no longer offers a blend mode. media3 1.5.1's compositor gives one frame per input, so a blend has nothing to read from. The enum and the GLSL stay for a version that can. |
| `Clip.transitionSpec` | a derived getter over `transition` and `transitionDurationMs`, both of which the exporter reads. A getter is not a field. |
| `Project.defaultPhotoDurationMs`, `defaultTransitionMs` | read by `AddClip`, which is where a clip is created. They reach the file indirectly, through the clip they produce. |
| `Project.defaultLayerDurationMs` | read by `AddLayer`, same reasoning. |
| `Layer.clipId` | **a field nobody fills.** `AddLayer` sets it to null and no code ever assigns it. It is not a user-facing promise, which is why it is not a defect of the same class — nothing on screen claims a layer belongs to a clip. Removing it needs a table rebuild for the foreign key, so it stays and is recorded here rather than silently removed or silently forgotten. If layers ever attach to clips, this is the column; until then it is a schema capability, not a feature. |

## The line the audit draws

A control, a menu row or a picker is a **promise**: the user presses it and something happens. A
field nothing fills is untidy. The twelve findings were all promises broken. `Layer.clipId` is
untidy, and it is listed above with its reason, because an audit that cannot say where it stops is
not an audit.
## What the reference does not have

- **No text editor screen.** Every layout was searched; only the options panel and the timeline
  item touch text layers. Text is edited in place on the preview. A modal editor would be a
  different app.
- **No top bar in the editor.** The project actions sit at the top of the 46 dip strip.

## In flight and next

| id | what | state |
|---|---|---|
| b8 | the layer popup: 160×196 dip, a 104 dip column, five rows at 24/28/32/28/24 dip | running |

Then, in order: the remaining reachable screens (establish the route from a tool before writing
one); the four disabled clip options — Opacity, Fade, Layer, Animation — each needs its engine
path; the transition picker, where Media3 1.5.1 supports a real duration but no
crossfade renderer, so only the duration is offered.

## Method, so it can be repeated

Render the screen to a PNG, measure it, compare against the value from the reference's own
resource files, fix, render again. Six disagreements were settled in minutes this way after hours
of arguing from memory, and the two that memory could never have produced — the panel arrives
from the right, and the standard curve is a pathData — came out of reading the animation
resources beside the layouts.

Measurement has its own trap, and it caught me twice on the same image: a card carrying a
gradient from slate to near-black matched the page background within my tolerance at the dark
end, so a probe at one y said the card was 74 dp tall and a probe at another said it was missing.
Sample the full extent of anything with a gradient before concluding it is wrong.

## Rules that have cost real time

1. **Never push before the merged tree builds.** A push that has not built is a failure reported
   as a success.
2. **Read `layout-land/` as well as `layout/`.** The editor differs between them in the action
   bar's axis and the panel's placement.
3. **Compile Kotlin in-process; cap the build.** This host has 2.5–6 GB depending on the day and
   a `pids.max` around 2000. `unable to create native thread` is a pid limit, not a heap limit,
   and adding memory makes it worse.
4. **Never tell an agent to "read the reference".** Quote the values it needs and forbid `cat` on
   `strings.xml` (230 KB) by name. One run died at seven minutes doing exactly that.
5. **Verify an agent by building its tree, not by reading its report.** A run can report success
   and commit nothing, or commit code that does not compile.
6. **Do not hand-edit generated files.** `KineMasterColors.kt` says so in its own header.
