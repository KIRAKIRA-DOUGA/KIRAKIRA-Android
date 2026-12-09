package moe.kirakira.feature.gallery

import androidx.annotation.StringRes
import kotlinx.serialization.Serializable
import moe.kirakira.R

internal enum class GalleryGroup(@param:StringRes val title: Int) {
    BUTTONS(R.string.component_gallery_group_buttons),
    SELECTION(R.string.component_gallery_group_selection),
    INPUTS(R.string.component_gallery_group_inputs),
    NAVIGATION(R.string.component_gallery_group_navigation),
    DISPLAY(R.string.component_gallery_group_display),
    FEEDBACK(R.string.component_gallery_group_feedback),
    OVERLAYS(R.string.component_gallery_group_overlays),
    FOUNDATIONS(R.string.component_gallery_group_foundations),
}

/** Entry names are stable IDs for navigation and grid state. */
@Serializable
internal enum class GalleryComponent(val group: GalleryGroup, @param:StringRes val title: Int) {
    TEXT_BUTTON(GalleryGroup.BUTTONS, R.string.component_gallery_text_button),
    ICON_BUTTON(GalleryGroup.BUTTONS, R.string.component_gallery_icon_button),
    FAB(GalleryGroup.BUTTONS, R.string.component_gallery_fab),
    TOGGLE_BUTTON(GalleryGroup.BUTTONS, R.string.component_gallery_toggle_button),
    FOLLOW_BUTTON(GalleryGroup.BUTTONS, R.string.component_gallery_follow_button),

    SWITCH(GalleryGroup.SELECTION, R.string.component_gallery_switch),
    CHECKBOX(GalleryGroup.SELECTION, R.string.component_gallery_checkbox),
    RADIO(GalleryGroup.SELECTION, R.string.component_gallery_radio),
    SEGMENTED(GalleryGroup.SELECTION, R.string.component_gallery_segmented),
    SLIDER(GalleryGroup.SELECTION, R.string.component_gallery_slider),
    CHIP(GalleryGroup.SELECTION, R.string.component_gallery_chip),

    TEXT_FIELD(GalleryGroup.INPUTS, R.string.component_gallery_text_field),
    PASSWORD(GalleryGroup.INPUTS, R.string.component_gallery_password),
    OTP(GalleryGroup.INPUTS, R.string.component_gallery_otp),
    COLOR_PICKER(GalleryGroup.INPUTS, R.string.component_gallery_color_picker),

    CONNECTED_LIST(GalleryGroup.NAVIGATION, R.string.component_gallery_connected_list),
    PAGER_TABS(GalleryGroup.NAVIGATION, R.string.component_gallery_pager_tabs),

    AVATAR(GalleryGroup.DISPLAY, R.string.component_gallery_avatar),
    BADGE(GalleryGroup.DISPLAY, R.string.component_gallery_badge),
    NUMBER(GalleryGroup.DISPLAY, R.string.component_gallery_number),
    EXPANDABLE_TEXT(GalleryGroup.DISPLAY, R.string.component_gallery_expandable_text),

    PROGRESS(GalleryGroup.FEEDBACK, R.string.component_gallery_progress),
    CONTENT_STATE(GalleryGroup.FEEDBACK, R.string.component_gallery_content_state),
    SNACKBAR(GalleryGroup.FEEDBACK, R.string.component_gallery_snackbar),

    DIALOG(GalleryGroup.OVERLAYS, R.string.component_gallery_dialog),
    MENU(GalleryGroup.OVERLAYS, R.string.component_gallery_menu),
    SHEET(GalleryGroup.OVERLAYS, R.string.component_gallery_sheet),

    SHADOW(GalleryGroup.FOUNDATIONS, R.string.component_gallery_shadow),
    ICON(GalleryGroup.FOUNDATIONS, R.string.component_gallery_icon),
    LOGO(GalleryGroup.FOUNDATIONS, R.string.component_gallery_logo),
}

internal val galleryComponentsByGroup = GalleryComponent.entries.groupBy { it.group }
