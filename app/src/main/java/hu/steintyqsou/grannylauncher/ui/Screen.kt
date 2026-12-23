package hu.steintyqsou.grannylauncher.ui

enum class Screen {
    HOME,
    PHONE,
    MESSAGES,
    SETTINGS,
    SETTINGS_CALL,
    SETTINGS_HANDLING,
    SETTINGS_RADIO,
    SETTINGS_ALERTS,
    SETTINGS_CAREGIVERS,
    SETTINGS_CAREGIVER,
    SETTINGS_ALERT_EVENTS,
    SETTINGS_ALERT_GROUP,
    SETTINGS_TELEGRAM,
    SETTINGS_TELEGRAM_CHATS,
    SETTINGS_MQTT,
    SETTINGS_ALERT_FORMAT,
    SETTINGS_BRIDGE,
    BRIDGE_WEB,
    AUTO_ANSWER,
    SOS,
    INCOMING,
    IN_CALL,
    REMOTE,
    CONTACT_EDITOR,
    CAMERA,
    GALLERY,
    ONBOARDING,

    // A kezdolap szerkesztoje es a feherlista - csak admin modban.
    HOME_EDIT,
    TILE_EDIT,
    APPS_PICK,
    APPS_ALLOWED;

    /**
     * Hova visz a VISSZA erről a képernyőről. A beállítások fa: almenüből a
     * főoldalra, onnan a kezdőlapra — nem egy gombnyomással a kezdőlapra, mert
     * a gondozó épp a következő almenüt keresné.
     */
    fun backTarget(): Screen = when (this) {
        SETTINGS_CALL, SETTINGS_HANDLING, SETTINGS_RADIO, SETTINGS_ALERTS -> SETTINGS
        SETTINGS_CAREGIVERS, SETTINGS_ALERT_EVENTS, SETTINGS_TELEGRAM, SETTINGS_MQTT,
        SETTINGS_ALERT_FORMAT -> SETTINGS_ALERTS
        SETTINGS_CAREGIVER -> SETTINGS_CAREGIVERS
        SETTINGS_ALERT_GROUP -> SETTINGS_ALERT_EVENTS
        SETTINGS_TELEGRAM_CHATS -> SETTINGS_CAREGIVER
        SETTINGS_BRIDGE -> SETTINGS_RADIO
        BRIDGE_WEB -> SETTINGS_BRIDGE
        AUTO_ANSWER -> SETTINGS_CALL
        REMOTE -> SETTINGS_RADIO
        GALLERY -> CAMERA
        TILE_EDIT, APPS_PICK, APPS_ALLOWED -> HOME_EDIT
        else -> HOME
    }
}
