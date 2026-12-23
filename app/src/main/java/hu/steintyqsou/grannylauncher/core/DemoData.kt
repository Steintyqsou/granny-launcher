package hu.steintyqsou.grannylauncher.core

import java.util.TimeZone

/**
 * Példaadatok a bemutatóhoz: névjegyek, kedvencek, hívásnapló és üzenetek.
 *
 * Friss telefonon minden lista üres, és a bemutató csak üres képernyőket
 * mutatna. Ezek csak a képernyőn élnek, a bemutató idejére — a telefon
 * névjegyzékébe és üzenetei közé semmi nem íródik. Mindenből annyi van, hogy
 * a lista görgethető legyen: a görgető nyilak is sorra kerülhessenek.
 *
 * A számok a kitalált tartományból valók (HU: 555, UK: 07700 900xxx), hogy
 * véletlenül se legyen valakié.
 */
object DemoData {

    data class Set(
        val contacts: List<Contact>,
        val favorites: List<Contact>,
        val callLog: List<CallEntry>,
        val inbox: List<Message>,
        val sent: List<Message>,
        /** Az olvasatlannak mutatott üzenetek kulcsai ([Message.key]). */
        val unreadKeys: kotlin.collections.Set<String>,
    )

    private val HU_NAMES = listOf(
        "Kovács Kata", "Nagy István", "Szabó Éva", "Tóth Péter", "Horváth Anna",
        "Kiss Gábor", "Varga Zsófia", "Molnár László", "Farkas Judit", "Balogh Tamás",
        "Papp Erika", "Takács Zoltán", "Juhász Dani", "Lakatos Ilona", "Mészáros Béla",
        "Oláh Margit", "Simon Ferenc", "Rácz Mária", "Fekete Csaba", "Szilágyi Edit",
        "Török Gyula", "Fehér Ágnes", "Balázs Ottó", "Gál Rozália", "Kocsis Imre",
        "Csonka Pál", "Dudás Irén", "Bíró Lajos", "Vass Klára", "Zsigmond Ernő",
    )

    private val EN_NAMES = listOf(
        "Emma Smith", "James Brown", "Olivia Jones", "William Taylor", "Sophia Wilson",
        "Henry Davies", "Grace Evans", "Jack Thomas", "Lily Roberts", "George Walker",
        "Amelia Wright", "Oscar Robinson", "Isla Thompson", "Arthur White", "Ava Hughes",
        "Noah Edwards", "Mia Green", "Leo Hall", "Freya Wood", "Harry Harris",
        "Ella Clarke", "Charlie Lewis", "Poppy Jackson", "Thomas Martin", "Ruby Cooper",
        "Alfie King", "Evie Baker", "Archie Morgan", "Daisy Bell", "Theo Ward",
    )

    private val HU_INBOX = listOf(
        "Szia Mama! Vasárnap megyünk ebédre, hozzunk valamit?",
        "Megvetted a gyógyszert?",
        "Holnap 10-kor jön a doktor, ne menj sehova.",
        "Hívj fel, ha ráérsz!",
        "Megérkeztünk, minden rendben.",
        "Ne felejtsd el bevenni a vérnyomás-gyógyszert!",
        "Szombaton hozom a bevásárlást.",
        "Láttad a fotókat az unokákról?",
        "Holnap esik, vigyél esernyőt!",
        "Köszi a sütit, nagyon finom volt!",
        "Boldog névnapot kívánok!",
        "Jó éjszakát, holnap hívlak.",
    )

    private val EN_INBOX = listOf(
        "Hi Mum! We're coming for lunch on Sunday, shall we bring anything?",
        "Did you get your medicine?",
        "The doctor is coming at 10 tomorrow, please stay in.",
        "Call me when you have a minute!",
        "We've arrived, everything is fine.",
        "Don't forget your blood pressure tablets!",
        "I'll bring the shopping on Saturday.",
        "Have you seen the photos of the grandkids?",
        "It's going to rain tomorrow, take an umbrella!",
        "Thanks for the cake, it was lovely!",
        "Happy birthday!",
        "Good night, I'll call you tomorrow.",
    )

    private val HU_SENT = listOf(
        "Köszönöm, minden rendben.", "Igen, megvettem.", "Rendben, itthon leszek.",
        "Hívj fel, kérlek!", "Köszönöm szépen!", "Jó éjszakát!",
    )

    private val EN_SENT = listOf(
        "Thank you, everything is fine.", "Yes, I got it.", "All right, I'll be home.",
        "Please call me!", "Thank you very much!", "Good night!",
    )

    private const val HOUR = 3_600_000L

    fun build(lang: AppLanguage, now: Long, zone: TimeZone): Set {
        val names = if (lang == AppLanguage.HU) HU_NAMES else EN_NAMES
        val contacts = names.mapIndexed { i, name ->
            Contact(name, number(lang, i), id = -(i + 1L), starred = i < FAVORITES)
        }.sortedBy { it.name }
        val favorites = contacts.filter { it.starred }

        fun label(t: Long) = RelativeTime.label(t, now, zone, lang)
        val byIndex = names.indices.associateWith { names[it] }

        // Hivasnaplo: vegyesen bejovo, kimeno, nem fogadott, nehany napra visszamenoleg.
        val callLog = (0 until CALLS).map { i ->
            val who = i % FAVORITES
            val t = now - (i * 5 + 1) * HOUR
            val missed = i % 4 == 0
            CallEntry(
                name = byIndex.getValue(who),
                number = number(lang, who),
                direction = if (missed || i % 2 == 0) CallDirection.INCOMING else CallDirection.OUTGOING,
                missed = missed,
                timeLabel = label(t),
                timestamp = t,
                unseen = missed && i < 8,
            )
        }

        val inboxTexts = if (lang == AppLanguage.HU) HU_INBOX else EN_INBOX
        val inbox = inboxTexts.mapIndexed { i, text ->
            val who = i % FAVORITES
            val t = now - (i * 7 + 2) * HOUR
            Message(byIndex.getValue(who), number(lang, who), label(t), text, t, MessageDirection.INCOMING)
        }
        val sentTexts = if (lang == AppLanguage.HU) HU_SENT else EN_SENT
        val sent = sentTexts.mapIndexed { i, text ->
            val who = i % FAVORITES
            val t = now - (i * 7 + 1) * HOUR
            Message(byIndex.getValue(who), number(lang, who), label(t), text, t, MessageDirection.OUTGOING)
        }
        // Az elso harom bejovo olvasatlan: igy a jelveny es az "uj uzenetek" lista sem ures.
        val unread = inbox.take(3).map { it.key }.toSet()

        return Set(contacts, favorites, callLog, inbox, sent, unread)
    }

    /** Kitalált, senkié nem lévő szám. */
    fun number(lang: AppLanguage, index: Int): String = when (lang) {
        AppLanguage.HU -> "+36 30 555 %04d".format(index + 1)
        AppLanguage.EN -> "+44 7700 900%03d".format(index + 1)
    }

    /** Ennyi kedvenc: annyi, hogy a lista görgethető legyen. */
    const val FAVORITES = 9
    private const val CALLS = 16
}
