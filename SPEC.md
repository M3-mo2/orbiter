# ORBITER — a clean-room mobile video editor, modelled on KineMaster

## What this repository is

ORBITER is an open-source Android video editor. It follows the *behaviour* and screen
structure of KineMaster 6.0.3 — recovered by static analysis of the shipped APK — but
shares no code with it. KineMaster's rendering engine is a closed native SDK
(`libnexeditorsdk.so`, `libnexralbody_audio.so`); ORBITER renders with Media3 Transformer
and its own GLSL shaders instead.

**Do not copy assets, strings, or code from the APK.** Match the product surface, not the
implementation. Every string in this project is written fresh.

## Evidence the design is based on

Recovered with REA (`rea-agents 7.0.0`, JADX headless MCP 0.8.0, apktool 2.11.1) from
`com.nexstreaming.app.kinemasterfree` 6.0.3.26166.GP — 22,679 classes, 5,379 resources,
5,688 decoded files, 2,705 strings.

### Screen inventory (from the decoded manifest, 57 activities)

```
SplashActivity → HomeActivity → HomeScreenActivity
HomeScreenActivity          project dashboard
MyProjectListActivity       all saved projects
ProjectEditorActivity       the timeline editor (the core screen)
PreviewPlayActivity         full-screen preview
ExportAndShareActivity      export pipeline
CamcorderActivity           in-app capture
CamcorderPreviewActivity    captured-take review
FontBrowserActivity         font picker
SettingsActivity            preferences
CodecLimitsSettings         encoder capability limits
AssetUpdateActivity         downloadable asset packs
StoreActivity               subscriptions
```

Supporting: `ShareIntentActivity` (receive media from other apps),
`KMSchemePendingActivity` (deep links), `AssetPackExtractionService`,
`ExtractionForegroundService`, `NexDownloadService` (asset pack downloads).

### Feature surface (from 2,705 strings, by prefix)

**Timeline clip actions** — Duplicate, Duplicate as Layer, Replace Clip,
Duplicate and reverse.

**Audio** — Auto Volume (compressor), Pitch, audio effects (Chipmunk, Deep, Modulation,
Robot), EQ presets (Natural, Bass/Treble Booster, Bass/Treble Reducer, Voice, AM Radio,
Hip-hop, Jazz, Pop, R&B, Rock), reverb spaces (Bathroom, Cathedral, Cave, Arena, Church,
Concert Hall, Echo Room), pan L/R, fade.

**Video effects** — blur family (Box, Gaussian, Motion, Radial, Zoom), mosaic family
(Square, Hexagon, Triangle).

**Blend modes (25)** — Normal, Add, Average, Color Burn, Color Dodge, Darken, Difference,
Exclusion, Glow, Hard Light, HardMix, Lighten, LinearBurn, LinearDodge, LinearLight,
Multiply, Negation, Overlay, Phoenix, PinLight, Reflect, Screen, Soft Light, Subtract,
VividLight. Plus an Opacity control.

**Chroma key** — Key Color, Tolerance, Detail Curve, Show Mask.

**Layer/caption/overlay model** — clips, layers, captions, stickers, handwriting
(brush size is a resource), plus per-layer transform.

### Palette (from `res/values/colors.xml`)

```
almost_black  #0A0E0F     dark          #20242C
dark_two      #14171C     dark_four     #2E2C3C
dark_five     #24222F     dark_six      #191C23
selected      #394550     unselected    #2B343D
audio music   #07A499 / #89CDD1
audio voice   #6843D3 / #A487F8
alert accent  #F95050
```

## Stack

| Concern | Choice | Why |
|---|---|---|
| Language | Kotlin 2.x | KineMaster is Kotlin/Java; Media3 is Kotlin-first |
| UI | Jetpack Compose + Material 3 | the only sane way to build a timeline without WebView |
| Rendering | **Media3 Transformer 1.5.x** | first-party, handles trim, sequence, overlays, audio mixing and effects without a licensed engine |
| Custom effects | Media3 `GlShaderProgram` (GLSL ES 2.0) | the 25 blend modes and the blur/mosaic families are shaders, not filters |
| Architecture | Clean Architecture + MVI | `:core:*` holds pure Kotlin; `:feature:*` holds Compose; no Android types in the domain |
| DI | Hilt | standard, testable |
| Persistence | Room | project model is relational (projects → clips → layers → keyframes) |
| Async | Coroutines + Flow | |
| Media probing | Media3 `MediaItem` + `MediaMetadataRetriever` fallback | |
| Build | Gradle KTS + version catalog | |
| CI | GitHub Actions (public repo, artifacts uploaded) | an unattended agent cannot be trusted to "build fine" locally |

## Module layout

```
:app                     Application, MainActivity, navigation host, theme
:core:model              Project, Clip, Layer, Transition, BlendMode, Effect, AudioSettings
:core:domain             use cases: CreateProject, AddClip, SplitClip, ApplyEffect,
                         ExportProject, ComputeTimelineGeometry
:core:data               Room entities + DAOs + repository impls + mappers
:core:media              Media3 wrappers: TransformerFactory, EffectCompiler, GlShader
:core:ui                 design system: theme, tokens, atoms, timeline primitives
:feature:home            project dashboard + grid + create button
:feature:editor          timeline editor: preview, track list, clip handles, toolbar
:feature:export          export sheet: resolution, bitrate, fps, progress
:feature:assets          font / effect / transition browsers
```

Rules:
- `:core:model` and `:core:domain` contain **no** `android.*` imports.
- Composables take state + `onEvent`, never a ViewModel.
- Every feature is a Gradle module; `:app` only wires.

## Milestones

Work in this order. Commit after each milestone — a committed partial that compiles beats
an uncommitted perfect one.

### M1 — skeleton that builds
- Gradle KTS multi-module, version catalog, Hilt, Compose, Room, Media3.
- `:app` launches to an empty `HomeScreen` with the ORBITER theme (palette above).
- **Gate: `./gradlew :app:assembleDebug` succeeds.**

### M2 — project model and persistence
- `Project`, `Clip`, `Layer`, `AudioSettings`, `BlendMode`, `EffectSpec` in `:core:model`.
- Room schema + DAOs + repository, with a migration-safe schema export.
- `HomeScreen` lists real projects from Room; create/rename/delete work.
- **Gate: unit tests for the repository pass; app builds.**

### M3 — the editor shell
- `ProjectEditorActivity` equivalent: `EditorScreen` with
  preview surface (top), transport bar, timeline (bottom), tool tray.
- Timeline: multi-track, horizontal scroll + pinch zoom, clip blocks drawn from the model,
  playhead, snap-to-playhead.
- **Gate: adding a clip from the device gallery inserts a block and updates the model.

### M4 — playback and trimming
- Media3 `ExoPlayer` preview with a composed `MediaItem` sequence from the timeline model.
- Trim handles (drag start/end), split at playhead, delete, duplicate, duplicate-as-layer.
- **Gate: a two-clip sequence plays through with the trims applied.

### M5 — effects and transitions
- `:core:media` `EffectCompiler`: maps `EffectSpec` → Media3 `Effect` objects.
- Implement at minimum: Gaussian/Box blur, square mosaic, opacity, and the 25 blend modes
  as a GLSL pipeline (a single shader with a `uniform int blendMode` switch is fine).
- Transitions between adjacent clips (crossfade first, then a second type).
- **Gate: applying a blend mode and an effect to a clip renders in the export preview.

### M6 — audio
- Volume envelope, fade in/out, pitch (via `SonicAudioProcessor`), a 5-band EQ, and the
  Auto Volume compressor preset.
- **Gate: a clip with a volume envelope exports with the envelope audible.**

### M7 — export
- `ExportScreen`: 480p/720p/1080p, bitrate, fps, output to `MediaStore`.
- Progress from Media3 `Transformer.getProgress`, cancellable.
- **Gate: exporting a 3-clip project produces a playable file; `MediaMetadataRetriever`
  reports the expected duration ±200 ms.**

### M8 — polish and proof
- Empty states, error states, dark theme only, haptics on trim.
- Screenshot tests for the editor at three timeline densities.
- README with a feature table mapping each ORBITER feature to the KineMaster evidence that
  motivated it.

## What NOT to build

- No cloud account, no subscription, no store. (KineMaster's `StoreActivity` and
  `SubscriptionActivity` are deliberately out of scope.)
- No asset-pack downloads (`NexDownloadService`) — ship a small built-in set.
- No chroma key in v1; leave the `BlendMode` enum open for it.
- No licensed fonts — bundle one OFL family.

## Ground rules for the agent

- Work only inside this repository.
- Do not download or extract anything from KineMaster beyond what is already in
  `docs/analysis/`.
- If a step needs a device or an emulator you do not have, implement it and mark it
  `UNVERIFIED` in the README rather than skipping it.
- The CI workflow is the authority on "it builds". Keep it green.
