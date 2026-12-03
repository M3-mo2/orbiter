# Reference screen structure

View hierarchies read out of the shipped reference layouts. Dimensions, ids and layout
relations are quoted as facts; no XML is copied into this repository.

## `home_screen_activity.xml` — home, top level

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

## `home_screen_menu.xml` — the home menu row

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

## `home_screen_project_list.xml` — a home section

```
<ConstraintLayout>
  <ConstraintLayout>
    <ImageView>
    <TextView>
  <TextView>
  <TextView>
  <RecyclerView>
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

## `project_editor_fragment.xml` — the editor, top level

```
<ConstraintLayout>
  <ConstraintLayout>
    <FrameLayout>
      <SurfaceView>
    <include>
    <include>
    <include>
    <include>
    <ImageView>
    <include>
    <include>
    <include>
    <include>
    <FrameLayout>
  <SkeletonFrameLayout>
    <include>
```

## `project_editor_main_preview.xml` — the preview area

```
<RoundedFrameLayout>
  <ConstraintLayout>
    <NexThemeView>
    <FrameLayout>
      <AppCompatImageView>
    <FrameLayout>
      <DurationSpinner>
      <Slider>
    <ImageView>
  <ShutterView>
```

## `project_editor_timeline.xml` — the timeline container

```
<RoundedFrameLayout>
  <TimelineView>
  <FrameLayout>
    <View>
```

## `project_editor_action_bars.xml` — the toolbar above the timeline

```
<RoundedFrameLayout>
  <include>
  <LinearLayout>
```

## `project_editor_options_panel.xml` — the options panel

```
<FrameLayout>
  <FragmentContainerView>
```

## `project_editor_full_preview.xml` — fullscreen preview

```
<FrameLayout>
  <ConstraintLayout>
    <NexThemeView>
  <FrameLayout>
    <CardView>
      <AppCompatImageView>
    <CardView>
      <AppCompatImageView>
```

## `timeline_track.xml` — one timeline track

```
<RelativeLayout>
```

## `timeline_item_secondary.xml` — a clip on a secondary track

```
<CardView>
  <TimelineItemLayout>
    <ClipThumbView>
    <View>
    <RelativeLayout>
      <ImageView>
      <TextView>
      <ImageView>
    <KeyFrameDrawingView>
```

## `timeline_item_transition.xml` — a transition marker

```
<TransitionRangeView>
  <TransitionIconView>
```
