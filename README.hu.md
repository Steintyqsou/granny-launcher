# Nagyi Launcher (Granny Launcher)

[English](README.md) · **Magyar**

Egyszerű kezdőképernyő Androidra, idős embereknek. Nagy gombok, kevés választás, és véletlenül nem lehet kilépni belőle. Ingyenes, nyílt forráskódú, és nem kell hozzá rootolni a telefont.

**[Letöltés](https://github.com/Steintyqsou/granny-launcher/releases/latest)** · Android 7.0 vagy újabb · magyar és angol nyelven

<table>
<tr>
<td align="center"><img src="docs/screenshots/hu-home.png" width="230" alt="Kezdőlap"><br>Kezdőlap</td>
<td align="center"><img src="docs/screenshots/hu-help.png" width="230" alt="Segítségkérés visszaszámlálással"><br>Segítségkérés</td>
<td align="center"><img src="docs/screenshots/hu-incoming-call.png" width="230" alt="Bejövő hívás"><br>Bejövő hívás</td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/hu-phone.png" width="230" alt="Névjegyek"><br>Telefon</td>
<td align="center"><img src="docs/screenshots/hu-messages.png" width="230" alt="Üzenetek"><br>Üzenetek</td>
<td align="center"><img src="docs/screenshots/hu-caregiver-home.png" width="230" alt="Kezdőlap gondozói módban"><br>Gondozói mód</td>
</tr>
</table>

## Egy kör a telefonon

Nagyjából ezt mutatja be a telefonon is a bemutató, az első beállítás végén.

**Kezdőlap.** Csak az van rajta, amit a gondozó kitett: Segítség, Telefon, Üzenetek, és ha kell, Kamera, Galéria, Zseblámpa, néhány kedvenc ember vagy alkalmazás.

**Segítség.** Megnyomásra tíz másodperc visszaszámlálás indul, utána a telefon kihangosítva felhívja a beállított számot. Ha véletlen volt, a Vissza gomb leállítja.

**Telefon.** Kedvencek, összes névjegy, hívásnapló és tárcsázó. A név melletti piros pötty azt jelzi, hogy az illető kereste, és még nem hívta vissza.

**Üzenetek.** Az új üzenetek nagy betűvel. Válaszolni kész mondattal is lehet, képet is lehet küldeni.

**Vissza.** Az alsó piros sáv bármelyik képernyőről a kezdőlapra visz.

**Gondozói mód.** Az órát 3 másodpercig nyomva tartva (vagy a két hangerőgombot együtt) a telefon PIN-kódot kér. Utána négy új ikon jelenik meg: fogaskerék a beállításokhoz, ceruza a kezdőlap szerkesztéséhez, lakat a visszazáráshoz, és ház, amivel a telefon saját kezdőképernyőjére lehet kilépni. Ha a kijelző lekapcsol, a gondozói mód magától véget ér.

A nagyi ezt nem tudja véletlenül előhozni, és a PIN nélkül nem is jut tovább.

## Miben más

- **Tényleg bezár, és mégsem kell hozzá root.** Az értesítési sávot nem lehet lehúzni, a rendszergombok le vannak takarva, és ha valahogy mégis megnyílna egy másik alkalmazás, a kezdőlap visszajön. Ezt a telefon akadálymentesítési szolgáltatásán keresztül csinálja, ami csak azt látja, melyik alkalmazás van elöl. Az ablakok tartalmát és a beírt szöveget nem olvassa.
- **Saját hívó- és üzenetképernyő.** Minden telefonon ugyanúgy néz ki, óriási Fogadás és Elutasítás gombbal. A kiválasztott hívókat magától felveszi, kihangosítva.
- **Rádiós vészgomb.** Egy olcsó 433 MHz-es távirányítóval (nyakba akasztható gomb, kulcstartó, falikapcsoló) hívást, segélyhívást vagy üzenetet lehet indítani akkor is, ha a telefon a másik szobában van. Ehhez egy házilag összerakható, pár ezer forintos Wi-Fi-s híd kell. [Építési leírás](esp8266/README.md)
- **Szól a családnak.** Ha merül az akkumulátor, segítséget kértek, kikapcsolták a telefont vagy elment a híd jele, a gondozók SMS-t vagy Telegram-üzenetet kapnak. Okosotthon-rendszerbe (MQTT) is mehet.
- **Nincs szerver, fiók, reklám.** Minden a telefonon marad, és csak oda megy üzenet, ahova a gondozó beállította.

## Tippek

- A bekapcsológombot semmilyen alkalmazás nem tudja letiltani. Egy tok, ami eltakarja, sokat segít.
- Érdemes a telefont töltőn tartani, például egy asztali állványban. 15% alatt a felső sávban piros „Töltsd fel!” jelenik meg.
- A Segítség gomb csak a beállított számot hívja, a 112-t magától nem.

## Telepítés

1. Töltsd le a `granny-launcher-<verzió>.apk` fájlt a [kiadások](https://github.com/Steintyqsou/granny-launcher/releases/latest) közül, és telepítsd a telefonra.
2. Indítsd el. A bevezető lépésről lépésre végigvisz mindenen: PIN, engedélyek, kezdőképernyő, telefon- és SMS-alkalmazás, őrző, akkumulátor, SOS szám.
3. A végén jön a bemutató, utána a telefon átadható.

Android 13-tól előfordul, hogy az őrzőt nem engedi bekapcsolni („Korlátozott beállítás”). Ilyenkor: Beállítások → Alkalmazások → Nagyi Launcher → jobb felső ⋮ → Korlátozott beállítások engedélyezése.

## Felelősségkizárás

A fejlesztésnél az egyszerűség és a megbízhatóság volt a legfontosabb szempont, ennek ellenére a programban előfordulhatnak hibák. A használatából eredő károkért ezért felelősséget nem vállalunk.

A távirányító gombjai és a telefon között egy Wi-Fi-s híd tartja a kapcsolatot. Ha a híd, a Wi-Fi vagy a telefon nem működik, a gomb megnyomására sem indul segélyhívás. Ezért a gombok mellé érdemes egy gyári, kifejezetten erre készült segélyhívó készüléket is tenni.

A program nem orvosi eszköz, és nem helyettesíti a 112-t.

## Fejlesztőknek

A forrás Kotlinban készült, JDK 17 és Android SDK 34 kell hozzá. Fordítás és tesztek: `.\selftest.ps1 -Apk`. A híd firmware-e és kapcsolási rajza az [`esp8266`](esp8266/README.md) mappában van, a riasztások kódjai az [`AlertEvent.kt`](app/src/main/java/hu/steintyqsou/grannylauncher/core/alert/AlertEvent.kt) fájlban.

## Licenc

[GPL-3.0](LICENSE). Szabadon használható és továbbadható, de aki módosítva adja tovább, annak a forráskódot is közzé kell tennie. Harmadik féltől származó részek: [THIRD_PARTY.md](THIRD_PARTY.md).
