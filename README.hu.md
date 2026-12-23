# Nagyi Launcher

[English](README.md) · **Magyar**

Egyszerű kezdőképernyő Androidra, idős embereknek. Nagy gombok, kevés választás, és véletlenül nem lehet kilépni belőle. Ingyenes, nyílt forráskódú, root nem kell hozzá.

**[⬇ Letöltés](https://github.com/Steintyqsou/granny-launcher/releases/latest)** · Android 7.0 vagy újabb · magyar és angol

---

## 1. A kezdőlap

<table>
<tr>
<td width="280"><img src="docs/screenshots/hu-home.png" width="260" alt="Kezdőlap"></td>
<td>

Csak az van rajta, ami kell: **Segítség**, **Telefon**, **Üzenetek**, és amit még kiteszel (Kamera, Galéria, kedvenc emberek, egy-két alkalmazás).

A piros szám a csempén: nem fogadott hívás vagy olvasatlan üzenet.

Kilépni nem lehet. Az értesítési sáv nem húzható le, a rendszergombok le vannak takarva, és ha mégis megnyílna valami más, a kezdőlap visszajön.

</td>
</tr>
</table>

## 2. Segítség

<table>
<tr>
<td width="280"><img src="docs/screenshots/hu-help.png" width="260" alt="Segítségkérés"></td>
<td>

Egy gombnyomás, tíz másodperc visszaszámlálás, és a telefon kihangosítva hívja a beállított számot. A gondozók közben üzenetet is kapnak.

Ha véletlen volt, a **Vissza** leállítja.

</td>
</tr>
</table>

## 3. Telefon

<table>
<tr>
<td width="280"><img src="docs/screenshots/hu-phone.png" width="260" alt="Telefon"></td>
<td>

Elsőre csak a **kedvencek** látszanak, nagy betűvel. Egy koppintás a névre, és már hív.

- **Összes névjegy**: a teljes lista
- **Hívásnapló**: ki hívott, kit hívtunk
- **Tárcsázás**: nagy számbillentyűzet

Piros pötty a név mellett: ő keresett, és még nem lett visszahívva.

</td>
</tr>
</table>

## 4. Üzenetek

<table>
<tr>
<td width="280"><img src="docs/screenshots/hu-messages.png" width="260" alt="Üzenetek"></td>
<td>

Elsőre csak az **olvasatlan** üzenetek látszanak.

- **Összes**: minden üzenet
- **Csevegések**: személyenként, a régiekkel együtt
- **Mentett**: amit olvasás közben elmentett
- **Üzenet küldés**: kész mondat vagy saját szöveg, kép is mehet

</td>
</tr>
</table>

## 5. Gondozói mód

<table>
<tr>
<td width="280"><img src="docs/screenshots/caregiver-clock.webp" width="260" alt="Gondozói mód: az óra nyomva tartása"><br><br><img src="docs/screenshots/hu-caregiver-home.png" width="260" alt="Gondozói mód"></td>
<td>

**Tartsd nyomva az órát 3 másodpercig**, és add meg a PIN-t. A nagyi ezt véletlenül nem hozza elő.

Négy új gomb jelenik meg:
⚙ beállítások · ✏ kezdőlap szerkesztése · 🔒 visszazárás · 🏠 kilépés a telefon saját kezdőképernyőjére

Ha a kijelző lekapcsol, a gondozói mód magától véget ér.

</td>
</tr>
</table>

### Amit gondozóként beállíthatsz

- 📞 **Hívás:** automatikus hívásfogadás a kiválasztott embereknél, automatikus kihangosítás, késleltetés a véletlen hívás ellen.
- 🖐 **Kezelés:** takaró csíkok, Vissza sáv, nagy billentyűzet, hosszú gombnyomás remegő kézhez, véletlen érintés elleni védelem.
- 📻 **Rádiós gombok:** egy olcsó 433 MHz-es távirányító gombja lehet
  - **gyorshívó** (felhív valakit),
  - **üzenetküldő** (SMS, Telegram egyszerre több embernek),
  - **funkciógomb** (SOS, hívás fogadása vagy bontása, alkalmazás megnyitása).

  Akkor is működik, ha a telefon a másik szobában van. Egy házilag összerakható Wi-Fi-s híd kell hozzá: [építési leírás](esp8266/README.md).
- 🔔 **Riasztások** (lent).

## 6. Riasztások a családnak

<table>
<tr>
<td width="280"><img src="docs/screenshots/hu-alerts.png" width="260" alt="Riasztások"></td>
<td>

A gondozók SMS-t vagy Telegram-üzenetet kapnak, ha történik valami:

- 🔋 **akkumulátor és töltés**
- 🆘 **segítségkérés**
- 📻 **a rádiós híd állapota**
- 📶 **telefon és hálózat**: újraindulás, kikapcsolás, Wi-Fi, repülő mód
- 🛡 **védelem**: kikapcsolt őrző, rossz PIN. Így az is kiderül, ha a nagyi próbálkozik.

Minden esemény külön kapcsolható. Okosotthonba (MQTT) is mehet.

</td>
</tr>
</table>

---

## Telepítés

1. Töltsd le az APK-t a [kiadások](https://github.com/Steintyqsou/granny-launcher/releases/latest) közül, és telepítsd.
2. Indítsd el. A bevezető végigvisz mindenen, a végén egy rövid bemutató jön.

Android 13-tól előfordul, hogy az őrzőt nem engedi bekapcsolni („Korlátozott beállítás”). Ilyenkor: Beállítások → Alkalmazások → Nagyi Launcher → ⋮ → Korlátozott beállítások engedélyezése.

**Tipp:** a bekapcsológombot semmilyen alkalmazás nem tudja letiltani. Egy tok, ami eltakarja, sokat segít. A telefont pedig érdemes töltőállványon tartani.

## Felelősségkizárás

A fejlesztésnél az egyszerűség és a megbízhatóság volt a legfontosabb szempont, ennek ellenére a programban előfordulhatnak hibák. A használatából eredő károkért ezért felelősséget nem vállalunk.

A távirányító gombjai és a telefon között egy Wi-Fi-s híd tartja a kapcsolatot. Ha a híd, a Wi-Fi vagy a telefon nem működik, a gomb megnyomására sem indul segélyhívás. Ezért a gombok mellé érdemes egy gyári, kifejezetten erre készült segélyhívó készüléket is tenni.

A program nem orvosi eszköz, és nem helyettesíti a 112-t.

## Fejlesztőknek

Kotlin, JDK 17, Android SDK 34. Fordítás és tesztek: `.\selftest.ps1 -Apk`. A híd firmware-e és kapcsolási rajza: [`esp8266`](esp8266/README.md). Riasztáskódok: [`AlertEvent.kt`](app/src/main/java/hu/steintyqsou/grannylauncher/core/alert/AlertEvent.kt).

## Licenc

[GPL-3.0](LICENSE). Szabadon használható és továbbadható, de aki módosítva adja tovább, annak a forráskódot is közzé kell tennie. Harmadik féltől származó részek: [THIRD_PARTY.md](THIRD_PARTY.md).
