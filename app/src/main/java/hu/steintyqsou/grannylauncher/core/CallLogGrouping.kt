package hu.steintyqsou.grannylauncher.core

/**
 * A híváslista tömörítése. Csak az EGYMÁS UTÁNI, ugyanattól a hívótól érkező
 * NEM FOGADOTT hívások vonódnak össze — a fogadottak sosem, és a közbeékelődő
 * másik hívó megszakítja a sorozatot.
 */
object CallLogGrouping {

    fun group(entries: List<CallEntry>): List<CallLogRow> {
        val rows = mutableListOf<CallLogRow>()
        for (entry in entries) {
            val last = rows.lastOrNull()
            if (entry.missed && last != null && last.missed && last.name == entry.name) {
                rows[rows.lastIndex] = last.copy(count = last.count + 1)
                continue
            }
            rows.add(
                CallLogRow(
                    name = entry.name,
                    number = entry.number,
                    timeLabel = entry.timeLabel,
                    direction = entry.direction,
                    missed = entry.missed,
                    count = 1,
                )
            )
        }
        return rows
    }

    /**
     * A jelvény száma. KÜLÖNBÖZŐ hívókat számol, nem hívásokat: ha Kata ötször
     * keresett, az egy elintéznivaló, nem öt.
     *
     * Csak a MÉG NEM LÁTOTT hívások számítanak. A nem fogadott hívás a naplóban
     * örökre ott marad; ha a jelvény azt számolná, visszahívás után sem tűnne
     * el, és a nagyi hiába keresné, mit kell még elintéznie.
     */
    fun missedCallerCount(entries: List<CallEntry>): Int =
        entries.filter { it.missed && it.unseen }.map { it.name }.toSet().size

    /**
     * Van-e ettől a számtól MÉG NEM LÁTOTT nem fogadott hívás.
     *
     * A kedvenc melletti piros pötty ezt mutatja. A `missed` önmagában nem jó:
     * az örökre igaz marad, tehát a pötty visszahívás után sem tűnne el.
     */
    fun hasUnseenMissedFrom(entries: List<CallEntry>, number: String): Boolean =
        entries.any { it.missed && it.unseen && PhoneNumbers.sameNumber(it.number, number) }

    fun describe(row: CallLogRow, lang: AppLanguage = AppLanguage.HU): String = when (lang) {
        AppLanguage.HU -> when {
            row.missed && row.count > 1 -> "Nem fogadott · ${row.count} hívás"
            row.missed -> "Nem fogadott"
            row.direction == CallDirection.INCOMING -> "Bejövő hívás"
            else -> "Kimenő hívás"
        }
        AppLanguage.EN -> when {
            row.missed && row.count > 1 -> "Missed · ${row.count} calls"
            row.missed -> "Missed"
            row.direction == CallDirection.INCOMING -> "Incoming call"
            else -> "Outgoing call"
        }
    }

    fun arrow(row: CallLogRow): String =
        if (row.missed || row.direction == CallDirection.INCOMING) "↙" else "↗"
}
