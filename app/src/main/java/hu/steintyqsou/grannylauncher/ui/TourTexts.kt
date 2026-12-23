package hu.steintyqsou.grannylauncher.ui

import hu.steintyqsou.grannylauncher.R
import hu.steintyqsou.grannylauncher.core.Tour

/** A bemutató lépéseinek szövege, és hogy melyik nézetet kell kiemelni. */
object TourTexts {

    fun message(step: Tour.Step): Int = when (step) {
        Tour.Step.HOME_CLOCK -> R.string.tour_home_clock
        Tour.Step.HOME_SOS -> R.string.tour_home_sos
        Tour.Step.HOME_PHONE -> R.string.tour_home_phone
        Tour.Step.PHONE_FAVORITES -> R.string.tour_phone_favorites
        Tour.Step.PHONE_CONTACTS -> R.string.tour_phone_contacts
        Tour.Step.PHONE_LOG -> R.string.tour_phone_log
        Tour.Step.PHONE_DIAL -> R.string.tour_phone_dial
        Tour.Step.PHONE_BACK -> R.string.tour_phone_back
        Tour.Step.HOME_MESSAGES -> R.string.tour_home_messages
        Tour.Step.MESSAGES_LIST -> R.string.tour_messages_list
        Tour.Step.MESSAGES_CHATS -> R.string.tour_messages_chats
        Tour.Step.MESSAGES_COMPOSE -> R.string.tour_messages_compose
        Tour.Step.HOME_FLASH -> R.string.tour_home_flash
        Tour.Step.HOME_CAMERA -> R.string.tour_home_camera
        Tour.Step.CAMERA_SHUTTER -> R.string.tour_camera_shutter
        Tour.Step.CAMERA_GALLERY -> R.string.tour_camera_gallery
        Tour.Step.TIP_CASE -> R.string.tour_tip_case
        Tour.Step.TIP_CHARGER -> R.string.tour_tip_charger
        Tour.Step.TIP_SPEED_DIAL -> R.string.tour_tip_speed_dial
        Tour.Step.KEEP_TRIAL -> R.string.tour_finish
        Tour.Step.SETTINGS_GEAR -> R.string.tour_settings
    }

    /**
     * A kiemelendő nézet azonosítója az épp látható képernyőn. Az `include`-olt
     * VISSZA sáv azonosítója a beillesztésé (`back`), nem a saját `back_bar`-ja.
     */
    fun viewId(target: Tour.Target): Int? = when (target) {
        Tour.Target.CLOCK -> R.id.clock
        Tour.Target.SOS -> R.id.sos_button
        Tour.Target.PHONE -> R.id.phone_button
        Tour.Target.MESSAGES -> R.id.messages_button
        Tour.Target.FAVORITES, Tour.Target.MESSAGE_LIST -> R.id.list
        Tour.Target.ALL_CONTACTS -> R.id.tab_contacts
        Tour.Target.CALL_LOG -> R.id.tab_log
        Tour.Target.DIAL -> R.id.tab_keypad
        Tour.Target.BACK -> R.id.back
        Tour.Target.CHATS -> R.id.chats_button
        Tour.Target.COMPOSE -> R.id.primary_button
        Tour.Target.FLASH -> R.id.flash_button
        Tour.Target.CAMERA -> R.id.camera_button
        Tour.Target.SHUTTER -> R.id.shutter
        Tour.Target.GALLERY -> R.id.gallery
        Tour.Target.GEAR -> R.id.gear_button
        Tour.Target.NONE -> null
    }
}
