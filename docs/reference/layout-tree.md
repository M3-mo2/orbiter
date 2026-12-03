# Reference layout structure

View hierarchies read out of the reference's layouts. Sizes and ids are quoted from the
shipped files; no XML is copied into this repository.

## `home_screen_activity.xml` — the app's home screen

```
<ConstraintLayout>
  <LottieAnimationView>
  <ConstraintLayout>
    <AppCompatImageView>
    <HomeScreenMenuView>
    <CardView>
      <ConstraintLayout>
        <ImageView>
        <TextView>
      <ImageView>
  <NestedVerticallyScrollView>
    <LinearLayout>
```

## `home_screen_project_list.xml` — the project list on home

```
<ConstraintLayout>
  <ConstraintLayout>
    <ImageView>
    <TextView>
  <TextView>
  <TextView>
  <RecyclerView>
```

## `home_screen_menu.xml` — the home menu

```
<LinearLayout>
  <LinearLayout>
    <ImageView>
    <TextView>
  <LinearLayout>
    <ImageView>
    <TextView>
  <ConstraintLayout>
    <ImageView>
    <ImageView>
    <TextView>
  <LinearLayout>
    <ImageView>
    <TextView>
  <LinearLayout>
    <ImageView>
    <TextView>
  <LinearLayout>
    <ImageView>
    <TextView>
```

## `home_screen_new_project.xml` — the new-project tile

```
<ConstraintLayout>
  <LinearLayout>
    <ImageView>
    <TextView>
  <ConstraintLayout>
    <MaxLineWidthTextView>
    <ImageView>
    <ImageView>
```

## `project_editor_timeline.xml` — the timeline container

```
<RoundedFrameLayout>
  <TimelineView>
  <FrameLayout>
    <View>
```

## `timeline_track.xml` — one timeline track

```
<RelativeLayout>
```
