# Reference: creating a project and browsing assets

## `fragment_create_project.xml` — the create-project screen

```
<ConstraintLayout layout_width=fill_parent layout_height=fill_parent background=@color/km5_dg6>
  <KMToolbar id=@id/toolbar layout_width=fill_parent layout_height=56.0dip background=@color/km5_dg6>
  <NestedScrollView layout_width=0.0dip layout_height=0.0dip>
    <ConstraintLayout layout_width=fill_parent layout_height=fill_parent>
      <TextView id=@id/new_project_name_text_view layout_width=wrap_content layout_height=wrap_content text=@string/new_project_name>
      <EditText id=@id/project_name_edit_text layout_width=0.0dip layout_height=44.0dip background=@drawable/search_field_selector>
      <TextView id=@id/aspect_ratio_text_view layout_width=wrap_content layout_height=wrap_content text=@string/setting_aspect_ratio>
      <ConstraintLayout id=@id/aspect_ratio_select_radio_group layout_width=0.0dip layout_height=wrap_content orientation=horizontal>
        <RadioButton id=@id/radio1 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_16v9 background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/radio2 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_9v16 background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/radio3 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_1v1 background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/radio4 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_4v3 background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/radio5 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_3v4 background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/radio6 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_4v5 background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/radio7 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_235v1 background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/radio8 layout_width=0.0dip layout_height=wrap_content text=@string/aspectratio_235v1 background=@drawable/selector_aspect_ratio_background>
        <HelperRadioGroup layout_width=wrap_content layout_height=wrap_content>
      <TextView id=@id/advanced_text_view layout_width=wrap_content layout_height=wrap_content text=@string/create_project_advanced_menu>
      <TextView id=@id/photo_display_mode_text_view layout_width=wrap_content layout_height=wrap_content text=@string/new_project_crop_setting>
      <ConstraintLayout id=@id/photo_display_mode_radio_group layout_width=0.0dip layout_height=wrap_content orientation=horizontal>
        <RadioButton id=@id/photo_display_mode_radio1 layout_width=0.0dip layout_height=wrap_content text=@string/new_project_crop_fit background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/photo_display_mode_radio2 layout_width=0.0dip layout_height=wrap_content text=@string/new_project_crop_fill background=@drawable/selector_aspect_ratio_background>
        <RadioButton id=@id/photo_display_mode_radio3 layout_width=0.0dip layout_height=wrap_content text=@string/new_project_crop_random background=@drawable/selector_aspect_ratio_background>
        <HelperRadioGroup layout_width=wrap_content layout_height=wrap_content>
      <TextView id=@id/photo_duration_text_view layout_width=wrap_content layout_height=wrap_content text=@string/new_project_duration>
      <TextView id=@id/photo_duration_value_text_view layout_width=wrap_content layout_height=wrap_content>
      <Slider id=@id/photo_duration_slider layout_width=0.0dip layout_height=wrap_content>
      <TextView id=@id/transition_duration_text_view layout_width=wrap_content layout_height=wrap_content text=@string/new_project_transition_duration>
      <TextView id=@id/transition_duration_value_text_view layout_width=wrap_content layout_height=wrap_content>
      <Slider id=@id/transition_duration_slider layout_width=0.0dip layout_height=wrap_content>
      <Group id=@id/advanced_view_group layout_width=wrap_content layout_height=wrap_content>
  <AppCompatButton id=@id/create_project_button layout_width=wrap_content layout_height=50.0dip text=@string/button_create_new_project>
```

## `dialog_create_project.xml` — its dialog variant

```
<LinearLayout layout_width=fill_parent layout_height=fill_parent orientation=vertical background=@color/km5_dg3>
  <RelativeLayout layout_width=fill_parent layout_height=44.0dip>
    <LinearLayout id=@id/close_ll layout_width=44.0dip layout_height=fill_parent>
      <ImageView layout_width=28.0dip layout_height=wrap_content>
    <TextView id=@id/textViewTitle layout_width=wrap_content layout_height=wrap_content text=@string/new_project_title>
    <LinearLayout id=@id/next_ll layout_width=wrap_content layout_height=fill_parent orientation=horizontal>
      <TextView layout_width=wrap_content layout_height=wrap_content text=@string/button_next>
      <ImageView layout_width=28.0dip layout_height=wrap_content>
  <NestedVerticallyScrollView id=@id/main_nsv layout_width=fill_parent layout_height=fill_parent>
    <LinearLayout layout_width=fill_parent layout_height=wrap_content orientation=vertical>
      <LinearLayout id=@id/project_rename_ll layout_width=fill_parent layout_height=wrap_content orientation=vertical>
        <RelativeLayout layout_width=fill_parent layout_height=wrap_content>
          <TextView id=@id/new_project_name_tv layout_width=wrap_content layout_height=wrap_content text=@string/new_project_name>
          <TextView id=@id/duplicate_error_tv layout_width=wrap_content layout_height=wrap_content text=@string/new_project_name_already_used>
        <RelativeLayout layout_width=fill_parent layout_height=wrap_content>
          <EditText id=@id/project_name_ev layout_width=fill_parent layout_height=wrap_content background=@drawable/search_field_selector>
          <ImageView id=@id/delete_iv layout_width=24.0dip layout_height=24.0dip>
      <LinearLayout id=@id/aspect_ratio_ll layout_width=fill_parent layout_height=wrap_content orientation=vertical>
        <TextView layout_width=wrap_content layout_height=wrap_content text=@string/setting_aspect_ratio>
        <ConstraintLayout layout_width=fill_parent layout_height=wrap_content>
          <LinearLayout id=@id/ratio16v9_ll layout_width=0.0dip layout_height=88.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
            <ImageView id=@id/ratio16v9_iv layout_width=56.0dip layout_height=wrap_content>
            <TextView id=@id/ratio16v9_tv layout_width=wrap_content layout_height=wrap_content text=@string/aspectratio_16v9>
          <LinearLayout id=@id/ratio9v16_ll layout_width=0.0dip layout_height=0.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
            <ImageView id=@id/ratio9v16_iv layout_width=56.0dip layout_height=wrap_content>
            <TextView id=@id/ratio9v16_tv layout_width=wrap_content layout_height=wrap_content text=@string/aspectratio_9v16>
          <LinearLayout id=@id/ratio1v1_ll layout_width=0.0dip layout_height=0.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
            <ImageView id=@id/ratio1v1_iv layout_width=56.0dip layout_height=wrap_content>
            <TextView id=@id/ratio1v1_tv layout_width=wrap_content layout_height=wrap_content text=@string/aspectratio_1v1>
          <LinearLayout id=@id/ratio4v3_ll layout_width=0.0dip layout_height=0.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
            <ImageView id=@id/ratio4v3_iv layout_width=56.0dip layout_height=wrap_content>
            <TextView id=@id/ratio4v3_tv layout_width=wrap_content layout_height=wrap_content text=@string/aspectratio_4v3>
          <LinearLayout id=@id/ratio3v4_ll layout_width=0.0dip layout_height=88.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
            <ImageView id=@id/ratio3v4_iv layout_width=56.0dip layout_height=wrap_content>
            <TextView id=@id/ratio3v4_tv layout_width=wrap_content layout_height=wrap_content text=@string/aspectratio_3v4>
          <LinearLayout id=@id/ratio4v5_ll layout_width=0.0dip layout_height=88.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
            <ImageView id=@id/ratio4v5_iv layout_width=56.0dip layout_height=wrap_content>
            <TextView id=@id/ratio4v5_tv layout_width=wrap_content layout_height=wrap_content text=@string/aspectratio_4v5>
          <LinearLayout id=@id/ratio235v1_ll layout_width=0.0dip layout_height=88.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
            <ImageView id=@id/ratio235v1_iv layout_width=56.0dip layout_height=wrap_content>
            <TextView id=@id/ratio235v1_tv layout_width=wrap_content layout_height=wrap_content text=@string/aspectratio_235v1>
      <TextView layout_width=wrap_content layout_height=wrap_content text=@string/new_project_crop_setting>
      <ConstraintLayout layout_width=fill_parent layout_height=wrap_content>
        <LinearLayout id=@id/fit_ll layout_width=0.0dip layout_height=88.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
          <ImageView id=@id/fit_iv layout_width=28.0dip layout_height=wrap_content>
          <TextView id=@id/fit_tv layout_width=wrap_content layout_height=wrap_content text=@string/new_project_crop_fit>
        <LinearLayout id=@id/fill_ll layout_width=0.0dip layout_height=0.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
          <ImageView id=@id/fill_iv layout_width=28.0dip layout_height=wrap_content>
          <TextView id=@id/fill_tv layout_width=wrap_content layout_height=wrap_content text=@string/new_project_crop_fill>
        <LinearLayout id=@id/random_ll layout_width=0.0dip layout_height=0.0dip orientation=vertical background=@drawable/shape_ra_6_km5_dg1>
          <ImageView id=@id/random_iv layout_width=28.0dip layout_height=wrap_content>
          <TextView id=@id/random_tv layout_width=wrap_content layout_height=wrap_content text=@string/new_project_crop_random>
      <RelativeLayout layout_width=fill_parent layout_height=wrap_content>
        <TextView layout_width=wrap_content layout_height=wrap_content text=@string/new_project_duration>
        <TextView id=@id/duration_value_tv layout_width=wrap_content layout_height=wrap_content>
      <CardView layout_width=fill_parent layout_height=67.0dip>
        <DurationSpinner id=@id/duration_spinner_clip layout_width=fill_parent layout_height=fill_parent background=@color/km5_dg5>
      <RelativeLayout layout_width=fill_parent layout_height=wrap_content>
        <TextView layout_width=wrap_content layout_height=wrap_content text=@string/new_project_transition_duration>
        <TextView id=@id/transition_value_tv layout_width=wrap_content layout_height=wrap_content>
      <CardView layout_width=fill_parent layout_height=67.0dip>
        <DurationSpinner id=@id/transition_length_ds layout_width=fill_parent layout_height=fill_parent background=@color/km5_dg5>
      <LinearLayout id=@id/importProjectButton layout_width=fill_parent layout_height=44.0dip orientation=horizontal background=@drawable/selector_import_button>
        <TextView layout_width=wrap_content layout_height=wrap_content text=@string/import_project_menu_list>
      <LinearLayout layout_width=fill_parent layout_height=wrap_content orientation=horizontal>
        <TextView layout_width=fill_parent layout_height=wrap_content text=@string/select_aspect_ratio_delete_msg>
```

## `asset_store_fragment.xml` — the asset store

```
<ConstraintLayout layout_width=fill_parent layout_height=fill_parent background=@color/pale_grey>
  <FrameLayout id=@id/category_menu_list layout_width=@dimen/my_asset_main_category_width layout_height=0.0dip>
    <RecyclerView id=@id/assetCategoryList layout_width=fill_parent layout_height=fill_parent background=@color/charcoal_grey>
    <RecyclerViewFastScrollerView id=@id/assetCategoryListFastScroller layout_width=fill_parent layout_height=fill_parent>
  <AssetListViewPager id=@id/assetListViewPager layout_width=0.0dip layout_height=0.0dip>
  <FragmentContainerView id=@id/nav_host_fragment layout_width=0.0dip layout_height=0.0dip>
```

## `asset_list_fragment.xml` — an asset list

```
<ConstraintLayout layout_width=fill_parent layout_height=fill_parent orientation=vertical>
  <include id=@id/asset_list_fragment_header_form>
  <ConstraintLayout id=@id/asset_list_fragment_list_container layout_width=fill_parent layout_height=0.0dip background=@color/optmenu_background_color>
    <include id=@id/asset_list_fragment_package_list layout_width=0.0dip layout_height=0.0dip>
    <View id=@id/asset_list_fragment_package_separator layout_width=1.0dip layout_height=0.0dip background=@color/pedit_background_color>
    <include id=@id/asset_list_fragment_item_list layout_width=0.0dip layout_height=0.0dip>
    <View id=@id/asset_list_fragment_list_separator layout_width=1.0dip layout_height=0.0dip background=@color/pedit_background_color>
    <include id=@id/asset_list_fragment_setting layout_width=0.0dip layout_height=0.0dip>
  <TextView id=@id/asset_list_fragment_error_text layout_width=fill_parent layout_height=0.0dip text=@string/transition_no_space background=@color/optmenu_background_color>
```
