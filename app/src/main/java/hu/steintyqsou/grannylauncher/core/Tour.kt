package hu.steintyqsou.grannylauncher.core

/**
 * Az élő bemutató: a valódi képernyőkön, lépésenként kiemel egy-egy gombot,
 * és elmondja, mire való.
 *
 * Sorrend: kezdőlap → Telefon minden menüpontjával → Üzenetek (SMS/MMS) →
 * vaku és kamera kipróbálása. A kipróbálós lépéseken a kiemelt gomb meg is
 * nyomható ([Step.tryIt]); máshol a bemutató alatt semmi nem nyomható, hogy
 * a gondozó ne tévedjen el közben.
 *
 * A képernyő és a kiemelt gomb itt csak név — a valódi nézetet a felület
 * keresi meg, így ez eszköz nélkül is mérhető.
 */
object Tour {

    enum class Target { CLOCK, SOS, PHONE, MESSAGES, FAVORITES, ALL_CONTACTS, CALL_LOG, DIAL, BACK,
        MESSAGE_LIST, CHATS, COMPOSE, FLASH, CAMERA, SHUTTER, GALLERY, GEAR, NONE }

    enum class Step(
        /** A [hu.steintyqsou.grannylauncher.ui.Screen] neve, ahol a lépés játszódik. */
        val screen: String,
        val target: Target,
        /** Kipróbálható: a kiemelt gomb megnyomható. */
        val tryIt: Boolean = false,
        /** Ehhez a lépéshez a vaku és a kamera be kell legyen kapcsolva. */
        val needsTrial: Boolean = false,
        /**
         * A kiemelt gombra koppintva magától továbblép. A kamera gomb
         * megnyitja a kamerát — ha a bemutató a kezdőlapon maradna, a
         * buborék a semmire mutatna. A zseblámpánál nem: annak a fényét meg
         * kell nézni, és a Tovább kapcsolja le.
         */
        val advanceOnTap: Boolean = false,
        /** A buborékban QR-kód is áll ([Links.SPEED_DIAL_INFO]) — a védett mód alatt böngésző nem nyílhat. */
        val showsLink: Boolean = false,
        /** Gondozói módban játszódik (a fogaskerék csak ott látszik). */
        val needsAdmin: Boolean = false,
    ) {
        HOME_CLOCK("HOME", Target.CLOCK),
        HOME_SOS("HOME", Target.SOS),
        HOME_PHONE("HOME", Target.PHONE),
        PHONE_FAVORITES("PHONE", Target.FAVORITES),
        PHONE_CONTACTS("PHONE", Target.ALL_CONTACTS),
        PHONE_LOG("PHONE", Target.CALL_LOG),
        PHONE_DIAL("PHONE", Target.DIAL),
        PHONE_BACK("PHONE", Target.BACK),
        HOME_MESSAGES("HOME", Target.MESSAGES),
        MESSAGES_LIST("MESSAGES", Target.MESSAGE_LIST),
        MESSAGES_CHATS("MESSAGES", Target.CHATS),
        MESSAGES_COMPOSE("MESSAGES", Target.COMPOSE),
        HOME_FLASH("HOME", Target.FLASH, tryIt = true, needsTrial = true),
        HOME_CAMERA("HOME", Target.CAMERA, tryIt = true, needsTrial = true, advanceOnTap = true),
        CAMERA_SHUTTER("CAMERA", Target.SHUTTER, tryIt = true, needsTrial = true, advanceOnTap = true),
        CAMERA_GALLERY("CAMERA", Target.GALLERY, needsTrial = true),
        /** Tok a véletlen kikapcsolás ellen. */
        TIP_CASE("HOME", Target.NONE),
        /** Töltőn tartás. */
        TIP_CHARGER("HOME", Target.NONE),
        /** A rádiós gyorshívó, hivatkozással. */
        TIP_SPEED_DIAL("HOME", Target.NONE, showsLink = true),
        /** Maradjon-e bekapcsolva a zseblámpa és a kamera. A válasz nem zárja le a bemutatót. */
        KEEP_TRIAL("HOME", Target.NONE),
        /**
         * Az utolsó lépés: gondozói módban a fogaskerék, a Beállítások. Rákoppintva
         * megnyílnak a Beállítások, és itt ér véget a bemutató.
         */
        SETTINGS_GEAR("HOME", Target.GEAR, tryIt = true, advanceOnTap = true, needsAdmin = true),
    }

    val STEPS: List<Step> = Step.values().toList()

    fun next(step: Step): Step? = STEPS.getOrNull(step.ordinal + 1)

    fun isLast(step: Step): Boolean = next(step) == null

    /** A jobb felső X-szel bármikor bezárható — nem szabad beleragadni. */
    const val CLOSABLE = true
}
