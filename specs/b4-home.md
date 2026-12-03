Rebuild the home screen to the reference's structure.

Read `docs/reference/editor-geometry.md` for the conventions this project uses; the numbers below
are read out of the reference's own layouts and dimens and are not to be second-guessed.

**Do not run Gradle.** Do not edit `core/ui/.../theme/KineMasterColors.kt` (generated). Own only
`feature/home` and `app`'s navigation graph.

## The reference's home, measured

`activity_main.xml` is a `BottomNavigationView` plus a `FragmentContainerView` — the shell.

`bottom_nav_menu.xml` has exactly **four** tabs, in this order, with these titles:

```
navigation_bar_home      Home
navigation_bar_search    Search
navigation_bar_create    Create
navigation_bar_me        Me
```

`home_screen_project_list.xml`:

- `projectListTextView`, **"My Projects"**, height **44 dip**
- `projectListMoreButton`, **"See All"**
- `projectListRecyclerView`, **horizontal**, `wrap_content` in both axes
- `noProjectGuideText`, a **88 dip** tall block containing an arrow and the message
  **"Tap the Create New button to start editing!"**

`item_home_project_list.xml` is a `CardView` of exactly **132 × 102 dip** holding a thumbnail
filling it, with the project name and a relative time stacked over the lower part, and a
`pressedOverlap` view for the press state.

`fragment_create_project.xml` — the Create New dialog:

```
new_project_name_text_view        "New Project"        label
project_name_edit_text            height 44 dip        the name field
aspect_ratio_text_view            "Aspect Ratio"       a row of ratio chips
advanced_text_view                "Advanced"           expands the block below
photo_display_mode_text_view      "Crop Setting"
photo_duration_text_view          "Photo Duration"     with its value on the right
transition_duration_text_view     "Transition Duration" with its value on the right
```

The strings are exact: `home_create_new` = **"Create New"**, `home_my_project` =
**"My Projects"**, `home_more_button` = **"See All"**, `home_new_project_guide_msg` =
**"Tap the Create New button to start editing!"**.

## Deliver

### 1. The shell

A `Scaffold` with a `NavigationBar` at the bottom carrying the four reference tabs in the
reference's order, and a `NavHost` above it. Home is the start destination. Search and Me render
an honest empty state naming what they will hold — do not invent content for them.

### 2. The home tab

- a header row: **"My Projects"** at 16 sp in `#FAFAFA`, taking 44 dp, with a **"See All"** action
  right-aligned in `#FF5B5B`
- a horizontally scrolling list of project cards, each **132 × 102 dp**, 8 dp apart, corner radius
  8 dp, with the thumbnail centre-cropped, a bottom scrim, and the name at 12 sp plus a relative
  time at 10 sp in `#D2D2D3`
- when there are no projects: the **88 dp** guide block with a down-pointing arrow and the exact
  message above
- a prominent **"Create New"** action

### 3. The create dialog

The six labelled rows above, in that order. The name field is 44 dp tall with a 14 dp radius.
Aspect ratio is a row of chips for **16:9, 9:16, 1:1, 4:3, 3:4, 4:5, 2.35:1** using the existing
`AspectRatio` enum. "Advanced" expands to reveal crop setting, photo duration and transition
duration. Creating a project inserts it in Room and opens the editor.

### 4. Tests

- the four tab titles are present in the reference's order
- a project card measures 132 × 102 dp
- the empty state shows the exact reference message
- the create dialog shows all six labels in order
- creating a project with a name and a ratio inserts exactly one project and navigates

## Gate

Commit:

```
feat(home): the reference's project gallery — 132x102 cards, four tabs, the guide block
```

Body: the four tab titles, the card size, the guide height and the six dialog labels, each with
the file it came from.

## Reading the reference without drowning

`/home/zerops/rea/work/dec/res/values/strings.xml` is 230 KB and `public.xml` is 925 KB. Reading
either whole fills your context and you get killed before writing a line of code — that is exactly
how the first attempt at this task ended, after seven minutes, with nothing written.

**Every string and number you need is already quoted in this spec.** Do not open `strings.xml`,
`public.xml`, `attrs.xml`, or `ids.xml`. If you believe one is missing, grep for that single name:

```
grep -o '<string name="home_more_button">[^<]*' /home/zerops/rea/work/dec/res/values/strings.xml
```

One name, one line. Never `cat`. Never read a layout this spec did not name.
