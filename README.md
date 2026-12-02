# ORBITER

A clean-room Android video editor that follows the product surface documented in
`docs/analysis/` without using code or assets from the analysed application.

## Milestone status

| Milestone | Status | Notes |
|---|---|---|
| M1 — buildable skeleton | Verified | Multi-module Gradle build, Compose theme, Hilt, Room and Media3 wired. |
| M2 — project model and persistence | Verified (build/tests) | Immutable model, Room schema with exported schema, repository round-trip tests, dashboard with create/rename/delete, editor placeholder. |

## What works in M2

- `:core:model` contains immutable project, clip, layer, audio, blend-mode and effect types.
- `:core:data` persists projects, clips, layers, audio settings and effects in Room. The
  schema is exported to `core/data/schemas/`.
- `:core:domain` owns the repository contract and the use cases for create, rename,
  delete, add clip, split clip and timeline geometry.
- `:feature:home` shows a project grid with a placeholder thumbnail, duration and clip
  count. The floating action button creates `Project N` and opens the editor placeholder.
  Long-pressing a card offers rename and delete.
- `:feature:editor` is an empty placeholder screen for the next milestone.

## Verification

The local gate is:

```sh
JAVA_HOME=/tmp/opencode/jdk17 ./gradlew :app:assembleDebug test
```

The supplied JDK in this environment is headless and has no `jlink`; the bundled JDK at
`/tmp/opencode/jdk17` is used for the Android build. The build and all unit tests pass:

- `ComputeTimelineGeometryTest`: empty timeline, single clip, overlapping offsets,
  speed-adjusted duration and trimmed source duration.
- `ProjectUseCasesTest`: create, rename, delete, add clip and split clip.
- `ProjectRepositoryImplTest`: Room round-trip against an in-memory database, ordering,
  updates and delete cascade.
- `ModelSurfaceTest`: the 25 documented blend modes plus the complete effect, layer and
  aspect-ratio families.

### UNVERIFIED

The dashboard and editor navigation could not be exercised on an emulator or physical
device in this environment. The Compose screens compile and are wired into `MainActivity`,
but the following runtime behaviours are **UNVERIFIED**:

- Rendering the project grid and empty state on a device.
- Creating a project from the FAB and navigating to the editor placeholder.
- Long-press rename and delete dialogs against the on-disk Room database.
