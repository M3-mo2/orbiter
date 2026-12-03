Rebuild the app's home screen so it matches the reference.

`docs/reference/layout-tree.md` holds the reference's home hierarchy, read out of its
layouts. Follow it.

**Do not run Gradle.** The parent builds; write code that compiles first time.

## What the reference's home screen is

From `home_screen_activity.xml`:

```
ConstraintLayout
  LottieAnimationView            <- an animated background mark
  ConstraintLayout
    AppCompatImageView           <- the app bar's icon
    HomeScreenMenuView           <- the menu row, a custom view
    CardView > ConstraintLayout > ImageView + TextView   <- the primary action card
  NestedVerticallyScrollView > LinearLayout
```

And `home_screen_project_list.xml`:

```
ConstraintLayout
  ConstraintLayout > ImageView + TextView   <- the section header with an icon
  TextView                                  <- the section's title
  TextView                                  <- a count / subtitle
  RecyclerView                              <- the projects
```

So the home screen is: **an animated header, a menu row, one primary action card, then
horizontally scrolling sections each with a titled header and a list.**

The current implementation is a grid of project cards under a title. That is a different
screen.

## Deliver

### 1. The layout

`feature/home`, top to bottom:

- **header**: the app name left, and on the right two icon buttons — search and settings.
  The reference animates a mark here; a subtle infinite shimmer on the logo is enough, and
  it must not cost frames (Compose `graphicsLayer` only).
- **menu row**: a horizontally scrolling row of icon+label items. The reference has six.
  Use: *New project*, *Tutorials*, *Assets*, *Settings*, *Help*, *About*. Each is a
  `Column { Icon; Text }` at the reference's 11 sp label size.
- **primary action card**: a wide `CardView`-styled card, first item, taller than the rest,
  with an image on the right and a title plus a one-line description on the left.
  Tapping it starts a new project.
- **sections**, each:
  - a header row with an icon, a title (16 sp semibold) and a trailing "See all" text
  - a `LazyRow` of project cards 168 dp wide with a 16:9 thumbnail, a name and a duration
  - sections in order: *Recent projects*, then *Projects*

An empty state is a single centred card saying there is nothing yet, with the primary
action repeated — not an empty RecyclerView.

### 2. The project card

`168 dp` wide, `16:9` thumbnail with the clip count bottom-right in a small pill, the name
below at 13 sp, and a 11 sp grey line with the date. A long press opens rename / duplicate /
delete.

### 3. The colours and type

Use `OrbiterPalette` and the reference's dark values from `docs/analysis/colors.md`. The
reference home is dark; if our current home is light, this is why it "does not look like the
reference at all". **Convert it.**

### 4. Motion

- the screen fades and slides in on first composition (200 ms)
- cards scale to 0.97 on press with a 90 ms spring
- sections stagger in by 40 ms

### 5. Tests

- the empty state renders
- with three projects, the Recent section shows three cards
- a long press on a card exposes rename and delete

## Gate

Commit:

```
feat(home): rebuild the home screen to the reference's structure
```

Body: what the previous screen looked like, what it looks like now, and which reference
layout file each region came from.
