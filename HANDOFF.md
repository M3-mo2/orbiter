# ORBITER — handoff

Read this and you know exactly where the work stands. Written 2026-12-04.

**If you are resuming: jump to [Resume here](#resume-here).**

---

## 1. Where everything lives

| what | where |
|---|---|
| host | `ssh zerops@10.22.248.10` (Alias: A) |
| repo | `/home/zerops/projects/orbiter` |
| branch | `master` |
| remote | `https://github.com/M3-mo2/orbiter` (public) |
| scratch | `/home/zerops/.hermes/cache/scratch/orbiter/` |
| reference APK (decompiled) | `/home/zerops/rea/work/dec/` |
| reference resources | `/home/zerops/rea/work/dec/res/{values,layout,drawable,assets}` |
| screenshots out | `feature/editor/build/screenshots/`, `feature/home/build/screenshots/` |
| Android SDK | `$HOME/android-sdk` — `export ANDROID_HOME=$HOME/android-sdk ANDROID_SDK_ROOT=$HOME/android-sdk` |

Commit identity is always:
`git -c user.name='MoHaMeD' -c user.email='macrogemini27@gmail.com'`
Push uses `https://git:$(cat ~/.gh_token)@github.com/M3-mo2/orbiter.git`.

---

## 2. What ORBITER is

An Android video editor that reproduces **KineMaster 6.0.3** — architecture, screens, theme
and behaviour. The decompiled APK is the only reference; there is no other source of truth.
minSdk 21, target 34, builds in GitHub Actions, installable on old and new Android.

The reference's Kotlin is obfuscated (`La/a;`, single-letter packages) — **only its resources
are usable**: `res/values/*.xml`, `res/layout*/`, `res/drawable*/` (1463 pngs, 181 of its own
vector drawables, 93 selectors), and `assets/` (15 fonts).

---

## 3. Released state

**v0.9.8 is published and verified** — `versionCode 908`, `versionName 0.9.8`, minSdk 21,
four ABIs, 17,324,542 bytes.

```
https://github.com/M3-mo2/orbiter/releases/download/v0.9.8/orbiter-v0.9.8.apk
```

Test count history: 64 → 99 → 127 → 138 → 156 → 164 → 202 → 211 → 244 → 251 → **265**.

The 13 defects found by the field-consumer audit are all fixed. The audit method is canonical:

```
grep -c '<field>' core/media/src/main/java/com/orbiter/core/media/ProjectExporter.kt \
                  core/media/src/main/java/com/orbiter/core/media/TimelinePlaylistFactory.kt
```

Zero occurrences of a model field in those two files means the feature is decorative — the
model, the event and the test all exist and the output path never reads it. That was the shape
of every one of the 13.

---

## 4. THE CURRENT JOB — make it look like KineMaster

The user's verdict on v0.9.7 was blunt and correct: *"التطبيق شكله بدائي جدا"*. The cause was
not the layout or the colours. It was that **every icon in the app was drawn with `Canvas`
primitives** by an agent that cannot see images — a rounded rectangle with a circle for the
photo browser, two bars for pause. Placed at the right coordinates, in the right colours, they
still looked like a wireframe.

v0.9.8 fixed the icons and fonts (210 pngs, 181 vectors, 15 fonts now in `core:ui`). The rest of
the visual work is split into seven units, written down in
`docs/reference/surface-language.md`.

### The seven units

| unit | what | status |
|---|---|---|
| **W1** | Surfaces: rim + body + hairline; gradient primary | **DONE, uncommitted, green** |
| **W2** | Timeline: 56dip clip lanes vs 36dip layer lanes | **DONE, uncommitted, green** |
| **W3** | Accent colour = the reference's red, not teal | **DONE, uncommitted, green** |
| **W4** | Panel chrome (`popup_bg_no_arrow.9`, `popup_shadow.9`) | not started |
| **W5** | Effect tiles (`img_transition_bg*`, `btn_add_transition`, `fx_folder`) | not started |
| **W6** | Selector states on every tappable thing | not started |
| **W7** | Typography + metrics parity sweep | not started |

### Resume here

The working tree holds W1–W3, **all green (265 tests, zero failures)**, not committed:

```
 M core/ui/.../component/OrbiterButton.kt
 M core/ui/.../theme/Color.kt
 M core/ui/.../timeline/TimelineTokens.kt
 M core/ui/.../component/OrbiterComponentsTest.kt
 M feature/editor/.../EditorContract.kt
 M feature/editor/.../timeline/TimelineCanvas.kt
?? core/ui/.../component/KineSurface.kt
?? core/ui/.../component/KineSurfaceTest.kt
?? core/ui/.../theme/AccentColourTest.kt
?? docs/reference/surface-language.md
?? feature/editor/.../TimelineRowHeightTest.kt
```

**First action on return:**

```bash
cd /home/zerops/projects/orbiter
# 1. commit and release W1-W3 as v0.9.9
git add -A && git -c user.name='MoHaMeD' -c user.email='macrogemini27@gmail.com' commit
T=$(cat ~/.gh_token)
git push "https://git:$T@github.com/M3-mo2/orbiter.git" HEAD:master
git tag -a v0.9.9 -m '0.9.9 - surfaces, lane heights, the reference red'
git push -f "https://git:$T@github.com/M3-mo2/orbiter.git" v0.9.9
# 2. then start W4
```

> **Branch note:** `git push HEAD:main` will fail — the branch here is `master`. Both exist on
> GitHub and `master` is ahead.

---

## 5. The measured facts, so they never have to be re-derived

### Surfaces — `res/drawable/bt_surface_.*.xml`

Rectangle **68 × 36 dip**, viewport 68 × 36. Three stacked layers:

| layer | inset | fill |
|---|---|---|
| outer rim | 0 – 0.5dp | `#15191D` |
| body | 2dp | `#2E2C3C` enabled · `#24222F` pressed |
| hairline | 2.5dp, 1dp stroke | `#FFFFFF` **@ 2%** |

Circle **34 × 34 dip**: radius 17 `#121319` → 14 `#2E2B3C` → 13.5 hairline.

Selected == enabled in the asset. Selection is shown by tinting the **icon** `km_red`.

### Primary button — `rect_gradient_red_round_enabled.xml`

```
gradient  #F8C17E → #FF5B5B  angle 0     (left to right)
corners   10dp
```

It is a gradient. A flat `#FF5B5B` is the shadow of it and cannot read as a lit surface.

### Text field — `selector_border_editbox.xml`

stroke 2dp · normal `#A1A1A2` · focused `#FFFFFF` · radius 14dp · fill transparent.

### Timeline — `res/values/dimens.xml`

```
timeline_clip_item_height          56dip   <- clips (video / image / audio)
timeline_layer_item_height         36dip   <- layers (text / sticker / effect)
timeline_clip_item_min_height      34dip
timeline_item_trimming_handle_width 9dip
timeline_item_padding               3dip
timeline_play_head_container_height 18dip
timeline_timescale_height          20dip
timeline_transition_icon_size      24dip   (18.5dip inside TimelineItemTransition)
timeline_transition_item_area_border_width 1dip
timeline_cts_box_height/top_margin 16dip / 2dip
```

`timeline_item_transition.xml`: `TransitionRangeView` (`bg_transition_range`) containing
`TransitionIconView` **18.5 × 18.5dip**, `@drawable/bg_timeline_transition_icon`,
`@drawable/ic_timeline_transition`.

### Colours — `res/values/colors.xml`

```
km_navy            #14171C      pedit_background_color @color/km_navy
km_light_cool_gray #E3E4E5      pedit_icon_color_nor
km_slate_medium    #383E49      pedit_button_color_nor  <- the action bar fill
km_red             #FF5B5B      pedit_icon_color_activated
#575C65                        pedit_icon_color_disable
#AFB0B3                        pedit_text_color
km5_dg1..dg6  #2E3036 #282B31 #1F2126 #1B1D21 #181A1E #131516
km5_1a1a26 km5_2b2937 km5_323040 km5_373544 km5_39384a
timeline_bg_color          #1F212A
timeline_track_even_bg     #252730
timeline_track_odd_bg      #1E212A
timeline_transition_area   #664A90E2
timeline_transition_area_border #33FFFFFF
timeline_scale_numbers     #4C4762
timeline_scale_marks       #363346
layerText #E4BD1E  layerSticker #DF4035  layerHandwriting #E07304
layerEffect #00A6F7  layerGroup #88C53F  layerMusic #07A499  layerVoice #6843D3
```

**Every one of those was checked against `colors.xml`.** An earlier note in this file's history
claimed some were invented; that was wrong, they are all the reference's. The real mistake was
using `km5_bluegreen` (`#07A499`, a *music layer* accent) as the app's active colour.

### Assets now in the project

```
core/ui/src/main/res/drawable-xxhdpi/   210 pngs (nine-patches keep their .9.png names)
core/ui/src/main/res/drawable/          181 vectors  ic_action_* ic_media_* ic_browser_*
core/ui/src/main/assets/fonts/          15 ttf  (bevan, creepster, knewave, lato-bold, ...)
```

Filtered out on purpose: `abc_*`, `exo_*`, `com_facebook_*`, `common_google_*`, `googleg_*`,
`messenger_*` — other people's library chrome, not the editor.

Icon sizes: `trackicon_*` 68px @xxhdpi = **22.67dp**; `ic_action_*` vectors declare **26dip**.

---

## 6. How to build, test, screenshot, release

Always over ssh, always no-daemon, always background with a poll — `terminal` dies at 420s.

```bash
# build + tests
ssh zerops@10.22.248.10 'cd /home/zerops/projects/orbiter && \
  export ANDROID_HOME=$HOME/android-sdk ANDROID_SDK_ROOT=$HOME/android-sdk && \
  ./gradlew :app:assembleDebug :core:ui:testDebugUnitTest :feature:editor:testDebugUnitTest \
            :feature:home:testDebugUnitTest :core:media:testDebugUnitTest \
            :core:model:test :core:domain:test :core:data:testDebugUnitTest \
            :app:testDebugUnitTest --no-daemon > /tmp/b.log 2>&1; \
  grep -E "^e: |FAILED|BUILD" /tmp/b.log | head -20'

# test count
find . -path "*/test-results/*/TEST-*.xml" -print0 | xargs -0 grep -ho \
  'tests="[0-9]*" skipped="[0-9]*" failures="[0-9]*"' | \
  awk -F'"' '{t+=$2;f+=$6} END {print "tests="t" failures="f}'

# screenshots
./gradlew :feature:editor:testDebugUnitTest --tests "*ScreenshotTest*" \
          :feature:home:testDebugUnitTest --tests "*HomeScreenshotTest*" --no-daemon
# pngs land in feature/{editor,home}/build/screenshots/
```

Screenshot harness: `feature/editor/src/test/java/.../ScreenshotTest.kt` — `View.draw(Canvas)`
in `GraphicsMode.NATIVE`, `@Config(sdk=[33], qualifiers="w800dp-h400dp-land-xhdpi")`,
1600×800. `captureToImage` does not work here (it waits for a real window redraw).

Release workflow fires on a tag; `versionCode = major*10000 + minor*100 + patch`.

---

## 7. Hard-won lessons — do not repeat these

**The agent cannot see images.** `vision_analyze` returns HTTP 400 on this model. Every "look at
the screenshot" is really "measure it with PIL". State this plainly to the user rather than
pretending; he noticed.

**Screenshots must go to the user in every report.** `MEDIA:/absolute/path.png`. He says
"ومتنساش سكرين شوتس" and means it.

**Do not delete a function while replacing its neighbour.** A `str.index` find-and-replace once
took out `ToolGlyph` along with `PlayGlyph` because the replacement span ran too far. Anchor
replacements on the next function's signature and assert the survivor exists.

**Python heredocs over ssh break on escaped quotes.** Write the script locally, `scp` it to
`/tmp`, run it. Every failed edit in this session was a quoting failure.

**`Typeface.create` silently returns a fallback** for an unknown name, so a test that asserts
"20 fonts are offered" passes while all 20 render identically. Assert pairwise distinctness.

**`LazyColumn` does not compose in Robolectric** — use a plain `Column` in anything a test renders.

**A panel that gains rows pushes controls below the fold.** `performScrollTo().performClick()`.

**Never build inside a worktree whose lane is still `running`.** Merge → build → push, in that
order.

**Blanket `replace` on a mapper hits both directions.** Anchor on the function name.

---

## 8. Limits that are real, not excuses

- **Export has never encoded a file on a device.** This host has no codec. Every export test
  asserts the `Composition` the exporter builds; none produces an MP4. Largest untested surface
  in the project — first thing to try on a phone.
- **No emulator.** No `/dev/kvm`, no binder, `mknod` EPERM. Robolectric `NATIVE` + `View.draw`
  is the only visual path.
- **25 blend modes cannot be honoured** by media3's `VideoCompositorSettings` — it exposes alpha,
  scale and translation only. Recorded honestly rather than faked.
- **21 of the reference's 31 activities** are commerce, web views and capability probes — out of
  scope. `Camcorder` uses `ACTION_VIDEO_CAPTURE` rather than the reference's own camera, with no
  in-app preview or retake.
- **Crop is four sliders**, not uCrop's drag rectangle: the preview is a `SurfaceView` the
  composable layer cannot see through.

---

## 9. Files worth opening first

```
docs/reference/surface-language.md      the surface measurements + the 7-unit plan
PLAN.md                                 overall state, the 13 defects, what is not done
docs/reference/editor-geometry.md       measured layout numbers
specs/b*.md                              per-lane implementation specs
core/ui/.../component/KineSurface.kt     the three-layer surface (W1)
core/ui/.../component/KineIcon.kt        draws a reference vector by resource id
feature/editor/.../timeline/TimelineCanvas.kt   the timeline (W2 touched it heavily)
core/ui/.../theme/KineMasterColors.kt    every colour from colors.xml
tools/gen_theme.py                      generates the theme — fix the generator, not the output
```

---

## 10. Blunt summary

The app works and every feature reaches the output. It now draws the reference's own icons and
fonts, its real surfaces, its two lane heights and its red. What is left is chrome (W4), effect
tiles (W5), touch states (W6) and a parity sweep (W7) — all with measured numbers already in
`docs/reference/surface-language.md`, so none of it needs to be guessed.

The honest gap that no amount of pixel work closes: **nobody has ever watched this app export a
video on a real phone.**
