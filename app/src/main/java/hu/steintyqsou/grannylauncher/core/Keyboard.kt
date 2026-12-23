package hu.steintyqsou.grannylauncher.core

import java.util.Locale

/**
 * A saját billentyűzet magja.
 *
 * Miért van saját billentyűzetünk? Mert a rendszer billentyűzete pont az, amit
 * ez a launcher kerül: apró gombok, és koppintásra azonnal ír, tehát a hosszú
 * gombnyomás mód sem véd tőle.
 *
 * A telefon billentyűzete választható, és saját kiosztás nélküli nyelvnél
 * kötelező — lásd [KeyboardChoice]. Ez a billentyűzet a nagy gombok miatt az
 * alapértelmezett.
 *
 * Itt csak a DÖNTÉSEK vannak, hogy eszköz nélkül is mérhetők legyenek; a
 * rajzolás a [hu.steintyqsou.grannylauncher.ui.KeyboardView]-ban.
 */
object Keyboard {

    /**
     * A kis- és nagybetű váltás MINDIG magyar szabály szerint.
     *
     * A rendszer nyelve nem feltétlenül magyar, és az alapértelmezett `Locale`
     * néma hibát okoz: török beállítás mellett az `"i".uppercase()` `"İ"`-t ad
     * (pontos nagy I), az `"I".lowercase()` pedig `"ı"`-t (pont nélküli i). A
     * szöveg ettől még elküldhető — csak épp értelmetlen betű kerül bele.
     */
    private val HU: Locale = Locale.forLanguageTag("hu")

    enum class Layout {
        /** Betűk — üzenetíráshoz és névhez. */
        LETTERS,

        /** Számok és írásjelek — ugyanannak a szövegnek a másik fele. */
        SIGNS,

        /** Telefonszám: csak az, ami tárcsázható. */
        PHONE,
    }

    /**
     * A teljes magyar ábécé EGYJEGYŰ betűi, ábécérendben.
     *
     * A többjegyűek (CS, GY, DZS…) szándékosan nincsenek külön gombon: a
     * betűikből kirakhatók, külön gombként viszont 44 gombot adnának, és minden
     * gomb kisebb lenne. A Q, W, X, Y viszont kell — nevekhez és külföldi
     * szavakhoz.
     */
    val LETTERS: List<String> = listOf(
        "A", "Á", "B", "C", "D",
        "E", "É", "F", "G", "H",
        "I", "Í", "J", "K", "L",
        "M", "N", "O", "Ó", "Ö",
        "Ő", "P", "Q", "R", "S",
        "T", "U", "Ú", "Ü", "Ű",
        "V", "W", "X", "Y", "Z",
    )

    val SIGNS: List<String> = listOf(
        "1", "2", "3", "4", "5",
        "6", "7", "8", "9", "0",
        ".", ",", "?", "!", "-",
        ":", "+", "/", "(", ")",
    )

    /** A tárcsázóval egyező kiosztás — ott már bevált. */
    val PHONE: List<String> = listOf(
        "1", "2", "3",
        "4", "5", "6",
        "7", "8", "9",
        "+", "0", "#",
    )

    /** Angol betűsor: A–Z, ékezet nélkül (és Q-W-X-Y-val együtt is 26 gomb). */
    val ENGLISH_LETTERS: List<String> = ('A'..'Z').map { it.toString() }

    /** A betűsor a launcher nyelvén. */
    fun letters(lang: AppLanguage): List<String> = when (lang) {
        AppLanguage.HU -> LETTERS
        AppLanguage.EN -> ENGLISH_LETTERS
    }

    fun keys(layout: Layout, lang: AppLanguage = AppLanguage.HU): List<String> = when (layout) {
        Layout.LETTERS -> letters(lang)
        Layout.SIGNS -> SIGNS
        Layout.PHONE -> PHONE
    }

    /** Hány gomb fér egy sorba. A telefonszám a megszokott 3 oszlopos rács. */
    fun columns(layout: Layout): Int = if (layout == Layout.PHONE) 3 else 5

    /** Van-e értelme betű/szám váltógombnak ezen a billentyűzeten. */
    fun canSwitchLayout(layout: Layout): Boolean = layout != Layout.PHONE

    /** A váltógomb párja: betűkről számokra és vissza. */
    fun toggled(layout: Layout): Layout = when (layout) {
        Layout.LETTERS -> Layout.SIGNS
        Layout.SIGNS -> Layout.LETTERS
        Layout.PHONE -> Layout.PHONE
    }

    const val MAX_MESSAGE = 480
    const val MAX_NAME = 40
    const val MAX_PHONE = DialPad.MAX_DIGITS

    /**
     * Egy gomb leütése.
     *
     * @param caps a NAGYBETŰ kapcsoló állása
     * @return az új szöveg — a hosszkorláton túl VÁLTOZATLAN
     */
    fun type(text: String, key: String, caps: Boolean, maxLength: Int): String {
        // Az elnyelt szóköz nem hiba, hanem védelem: a sor elejére tett szóköz
        // és a dupla szóköz csak a szöveget rontja el, észrevétlenül.
        if (key == " " && (text.isEmpty() || text.endsWith(" "))) return text
        if (text.length >= maxLength) return text
        return text + shape(key, caps, text)
    }

    fun backspace(text: String): String = text.dropLast(1)

    /**
     * Nagybetű kell-e ide?
     *
     * A kapcsolón kívül a mondat eleje is nagybetűs — enélkül a nagyi minden
     * üzenete kisbetűvel kezdődne, és emiatt nyúlna a kapcsolóhoz.
     */
    private fun shape(key: String, caps: Boolean, text: String): String =
        if (caps || startsSentence(text)) key.uppercase(HU) else key.lowercase(HU)

    /**
     * Új mondat kezdődik-e? Csak akkor, ha a mondatzáró jel után MÁR van szóköz
     * — különben maga a pont utáni betű is nagy lenne (`Ma.M`).
     */
    fun startsSentence(text: String): Boolean {
        val trimmed = text.trimEnd()
        if (trimmed.isEmpty()) return true
        if (trimmed.length == text.length) return false
        return trimmed.last() in ".!?"
    }

    /**
     * A beírt szöveg betűmérete a hossz szerint zsugorodik, hogy a hosszú
     * üzenet is elférjen a kijelzőn. A [DialPad] ugyanezt teszi a számmal.
     */
    fun displayTextSizeSp(length: Int): Int = when {
        length <= 40 -> 34
        length <= 90 -> 30
        length <= 160 -> 26
        else -> 22
    }
}
