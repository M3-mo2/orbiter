# Reference screen structure — the editor

Read out of the shipped layouts. Includes are shown resolved by layout name so the
screen's composition is visible. No XML is copied into this repository.

## `project_editor_fragment.xml` — the editor, top level

```
<ConstraintLayout id=@id/project_editor_fragment_base layout_width=fill_parent layout_height=fill_parent background=@color/km5_dg6>
  <ConstraintLayout id=@id/project_editor_fragment_contents_container layout_width=fill_parent layout_height=fill_parent>
    <FrameLayout id=@id/project_editor_fragment_scratch_surface_view_container layout_width=wrap_content layout_height=wrap_content>
      <SurfaceView id=@id/project_editor_fragment_scratch_view layout_width=1.0px layout_height=1.0px>
    <include layout=project_editor_action_bars id=@id/project_editor_fragment_project_action_bars layout_width=46.0dip layout_height=0.0dip>
    <include layout=project_editor_action_bars id=@id/project_editor_fragment_timeline_action_bars layout_width=0.0dip layout_height=0.0dip>
    <include layout=project_editor_options_panel id=@id/project_editor_fragment_options_panel layout_width=0.0dip layout_height=@dimen/editor_option_height background=@color/pedit_background_color>
    <include layout=project_editor_main_preview id=@id/project_editor_fragment_main_preview_container layout_width=0.0dip layout_height=0.0dip>
    <ImageView id=@id/project_editor_fragment_remove_watermark layout_width=29.0dip layout_height=wrap_content>
    <include layout=project_editor_timeline id=@id/project_editor_fragment_timeline layout_width=0.0dip layout_height=0.0dip>
    <include layout=project_editor_floating_preview id=@id/project_editor_fragment_floating_preview layout_width=0.0dip layout_height=0.0dip>
    <include layout=project_editor_browser id=@id/project_editor_fragment_browser layout_width=0.0dip layout_height=0.0dip>
    <include layout=project_editor_full_preview id=@id/project_editor_fragment_full_preview layout_width=0.0dip layout_height=0.0dip>
    <FrameLayout id=@id/EditFullScreenAdContainer layout_width=fill_parent layout_height=fill_parent background=@color/transparent>
  <SkeletonFrameLayout id=@id/project_editor_fragment_skeleton_container layout_width=fill_parent layout_height=fill_parent background=@color/km5_dg6>
    <include layout=project_editor_fragment_skeleton_container layout_width=fill_parent layout_height=fill_parent>
```

## `project_editor_action_bars.xml` — the toolbar above the timeline

```
<RoundedFrameLayout layout_width=fill_parent layout_height=fill_parent>
  <include layout=audio_level_meter_form id=@id/project_editor_action_bars_audio_level_meter>
  <LinearLayout id=@id/project_editor_action_bars_actions layout_width=fill_parent layout_height=fill_parent orientation=vertical background=@color/km_slate_medium>
```

## `project_editor_main_preview.xml` — the preview area

```
<RoundedFrameLayout layout_width=fill_parent layout_height=fill_parent>
  <ConstraintLayout id=@id/project_editor_main_preview_container layout_width=fill_parent layout_height=fill_parent background=#ff282a34>
    <NexThemeView id=@id/project_editor_main_preview_theme layout_width=0.0dip layout_height=0.0dip>
    <FrameLayout id=@id/project_editor_main_preview_expand_button layout_width=32.0dip layout_height=32.0dip background=@drawable/selector_bt_preview_screen_control_bg>
      <AppCompatImageView id=@id/project_editor_main_preview_expand_icon layout_width=24.0dip layout_height=wrap_content>
    <FrameLayout id=@id/project_editor_main_preview_spinner_container layout_width=0.0dip layout_height=wrap_content background=#ff1e1d28>
      <DurationSpinner id=@id/project_editor_main_preview_duration_spinner layout_width=fill_parent layout_height=56.0dip background=@color/duration_spinner_bg>
      <Slider id=@id/project_editor_main_preview_filter_strength_slider layout_width=fill_parent layout_height=66.0dip>
    <ImageView id=@id/project_editor_main_preview_watermark layout_width=wrap_content layout_height=32.0dip>
  <ShutterView id=@id/project_editor_main_preview_shutter_view layout_width=fill_parent layout_height=fill_parent background=#ffffffff>
```

## `project_editor_timeline.xml` — the timeline container

```
<RoundedFrameLayout layout_width=fill_parent layout_height=fill_parent>
  <TimelineView id=@id/project_editor_timeline_view layout_width=fill_parent layout_height=fill_parent>
  <FrameLayout id=@id/project_editor_timeline_bookmark_container layout_width=fill_parent layout_height=16.0dip>
    <View id=@id/project_editor_timeline_bookmark layout_width=70.0dip layout_height=fill_parent>
```

## `project_editor_options_panel.xml` — the options panel

```
<FrameLayout layout_width=fill_parent layout_height=fill_parent>
  <FragmentContainerView id=@id/project_editor_options_panel_container layout_width=fill_parent layout_height=fill_parent>
```

## Scratch notes on the preview chrome

Reading `project_editor_main_preview.xml` in full: the container is `#ff282a34`, the expand
control is 32 dp with a 24 dp icon, the spinner strip is 56 dp on `#ff1e1d28`, the filter
slider is 66 dp and sits directly above the spinner, the watermark is 32 dp, and a
`ShutterView` covers everything in `#ffffffff` for capture flashes.
