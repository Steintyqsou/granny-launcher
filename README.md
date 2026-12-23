# Granny Launcher (Nagyi Launcher)

**Magyar** · [English](README.en.md)

Nagy gombos kezdőképernyő idős embernek, a meglévő telefonjára. Véletlenül nehéz kilépni belőle.

**[Letöltés (legújabb kiadás)](https://github.com/Steintyqsou/granny-launcher/releases/latest)** · ingyenes · Android 7.0 vagy újabb · nem kell feltörni a telefont

## Mi a baj, és mi változik

A nagyi megérint valamit, és máris egy ismeretlen menüben van. Ha éppen ekkor van baj, segítséget sem tud hívni. Ezzel az alkalmazással nagy csempék várják: Segítség, Telefon, Üzenetek, és amit te még kiteszel. Ha nem engedélyezett alkalmazás kerül elő, a kezdőlap visszajön. A beállításokat a te PIN-kódod védi.

## Így néz ki

<table>
<tr>
<td align="center"><img src="docs/screenshots/hu-home.png" width="230" alt="Kezdőlap: óra, Segítség, Kamera, Telefon és Üzenetek csempe"><br><b>Kezdőlap</b><br>Csak az van rajta, ami kell</td>
<td align="center"><img src="docs/screenshots/hu-help.png" width="230" alt="Segítségkérés: visszaszámlálás, Hívás most és Vissza gomb"><br><b>Segítség</b><br>Visszaszámol, aztán hív</td>
<td align="center"><img src="docs/screenshots/hu-incoming-call.png" width="230" alt="Bejövő hívás: zöld Fogadás és piros Elutasítás gomb"><br><b>Bejövő hívás</b><br>Zöld: felveszi, piros: elutasítja</td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/hu-phone.png" width="230" alt="Névjegyek nagy betűkkel, nagy görgető gombokkal"><br><b>Telefon</b><br>Nagy nevek, nagy görgető gombok</td>
<td align="center"><img src="docs/screenshots/hu-messages.png" width="230" alt="Üzenetek listája nagy betűkkel"><br><b>Üzenetek</b><br>Rögtön látszik, ki mit írt</td>
<td align="center"><img src="docs/screenshots/hu-caregiver-home.png" width="230" alt="Kezdőlap gondozói módban, négy további ikonnal"><br><b>Gondozói mód</b><br>PIN után négy új ikon</td>
</tr>
</table>

Valódi telefonon készült képek. A nevek, a számok és az üzenetek kitaláltak.

- **Piros csempe (Segítség):** segítséget hív.
- **Kerek lámpa gomb:** zseblámpa.
- **Szürke négyzet:** lekapcsolja a kijelzőt, a bekapcsológomb helyett.
- **Piros szám a csempén:** ennyi embert kell visszahívni, illetve ennyi olvasatlan üzenet van.
- **Több oldalas kezdőlapnál** alul az **Előző** és a **Következő** gomb lapoz.

## Mit tud

**A nagyinak**

- Nagy, erős kontrasztú csempék: Segítség, Telefon, Üzenetek, Kamera, Galéria, Zseblámpa, gyorshívó névjegy, engedélyezett alkalmazások.
- A Kamerát a bemutató ajánlja fel. Később bármikor felveheted vagy leveheted.
- Hívásnál óriási gombok: Fogadás, Elutasítás, Bontás.
- Az általad kijelölt névjegyek hívását a telefon 10 másodperc után fogadja, kihangosítva.
- Üzenetek nagy betűkkel, képekkel (MMS). Saját nagy gombos billentyűzet, vagy a telefoné.
- A piros **Vissza** sáv alapból a kezdőlapra visz. A menükben a cím előtti **‹** nyíl egyet lép vissza.
- Fent óra, Wi-Fi, térerő és akkumulátor látszik.
- Felébresztés után három számozott sarkot kell sorban megérinteni: 1, 2, 3. Ez véd a véletlen nyomkodástól.
- Magyarul és angolul is tud.

**A gondozónak**

- Te döntöd el, mi nyílhat meg. Erre való a védett mód.
- A védett módot az „őrző” tartja fenn, egy akadálymentesítési szolgáltatás a telefonon.
- Az őrző figyeli, melyik alkalmazás van elöl. Kiszűri az Áttekintés, a Menü és az Asszisztens gombot.
- Az ablakok tartalmát és a beírt szöveget nem olvassa.
- Te rendezed a kezdőlapot: sorrend, felirat, szín, méret, több oldal.
- Riasztást kaphatsz a bajról.

## Ha megnyomja a Segítség gombot

1. 10 másodperces visszaszámlálás indul. Ha véletlen volt, a **Vissza** leállítja.
2. A **Hívás most** gombbal azonnal hívhat.
3. A telefon az általad megadott **egy** SOS számot hívja, kihangosítva.
4. A gondozók riasztást is kapnak, ha beállítottad őket. Ez alapból be van kapcsolva.

> **SOS szám nélkül a gomb nem hív.** A 112-t magától nem hívja.

## Telepítés

1. Töltsd le a telefonra a `granny-launcher-<verzió>.apk` telepítőfájlt a [legújabb kiadásból](https://github.com/Steintyqsou/granny-launcher/releases/latest).
2. Telepítsd. Ehhez engedélyezni kell az „ismeretlen forrásból” telepítést.
3. Indítsd el, és kövesd a **bevezetőt**:
   - nyelv (magyar vagy angol);
   - gondozói **PIN-kód**;
   - **engedélyek**;
   - alapértelmezett **kezdőképernyő** (válaszd a Nagyi Launchert, és „Mindig”);
   - alapértelmezett **telefon-** és **SMS-alkalmazás**;
   - **őrző** bekapcsolása (Akadálymentesítés → Nagyi Launcher őrző);
   - **akkumulátor-optimalizálás** kikapcsolása, különben a rendszer leállíthatja a háttérfigyelést;
   - **SOS szám**.
4. A végén rövid bemutató mutatja meg a képernyőket. Az X-szel bármikor bezárható.

**Nem engedi bekapcsolni az őrzőt?** Android 13-tól a böngészőből telepített alkalmazásnál ez előfordulhat („Korlátozott beállítás”). Feloldás: Beállítások → Alkalmazások → Nagyi Launcher → ⋮ → Korlátozott beállítások engedélyezése. A menü neve gyártónként eltérhet.

### Belépés gondozói módba

Tartsd nyomva **3 másodpercig az órát** a kezdőlapon. Vagy nyomd együtt 3 másodpercig a **hangerő fel és le** gombot. Utána írd be a PIN-t.

Ekkor négy ikon jelenik meg:

- **fogaskerék:** beállítások;
- **ceruza:** a kezdőlap szerkesztése;
- **lakat:** vissza a védett módba;
- **ház:** kikapcsolja a védett módot, és a telefon saját kezdőképernyőjére vált.

Ha a telefon elalszik, a gondozói mód magától véget ér.

A ceruzával így rendezed a kezdőlapot. Húzással sorba rakod a gombokat, koppintással szerkeszted őket:

<img src="docs/screenshots/hu-edit-home.png" width="230" alt="A kezdőlap szerkesztője: gombok sorrendje, Új gomb, Sorok egy oldalon">

Először ellenőrizd az **SOS számot** (Beállítások → Hívás), aztán a kezdőlap csempéit. Ha kell, állítsd be a riasztásokat és a rádiós gombot.

## Riasztások a családnak

Beállítások → **Riasztások** (csak gondozói módban).

<img src="docs/screenshots/hu-alerts.png" width="230" alt="Riasztások menü: küldés be- és kikapcsolása, Gondozók, Események, Telegram, MQTT">

- Jelezhet például alacsony akkumulátort (alapból 20% és 10%), segítségkérést, kikapcsolt őrzőt.
- Több gondozó is lehet. Mindegyik megkap minden bekapcsolt riasztást.
- Alapból interneten (Telegram) megy, és ha az nem sikerül, SMS-ben.
- Gondozónként választható még: csak SMS, vagy Telegram és SMS is. Egyik mező sem kötelező.
- Okosotthon-rendszerbe is küldhető (lásd a műszaki részt).
- Minden esemény külön kapcsolható.
- A **Próbaüzenet** gombbal minden küldési mód egyszerre kipróbálható.

## Rádiós vészgomb (nem kötelező)

Arra jó, ha a telefon a másik szobában van. Kell hozzá:

- egy olcsó, 433 MHz-es távirányító (kulcstartó, nyakba akasztható gomb vagy falikapcsoló);
- egy házilag összerakható, néhány ezer forintos Wi-Fi-s „híd” (ESP8266 lapkával).

A gomb lezárt kijelzőnél is működik. Ehhez az alkalmazást ki kell venni az akkumulátor-optimalizálás alól.

> A rádiós gombról indított SOS **azonnal hív**, visszaszámlálás nélkül, kihangosítva. Ez szándékos.

Egy gombhoz választhatsz: SOS-hívás, gyorshívás, hívás fogadása vagy bontása, alkalmazás megnyitása. Küldhet üzenetet is, egyszerre több címzettnek (SMS, Telegram, okosotthon).

1. Építsd meg a hidat: **[építési segédlet](esp8266/README.md)**.
2. Beállítások → Rádiós gombok → **Rádiós híd használata**: be.
3. Ugyanott **Program**: nyomd meg a távirányító gombját, és válaszd ki a feladatát.
4. Később: **Módosít** (címzettek, szöveg, szám, alkalmazás), **Más feladat** (minden lecserélődik) vagy **Törlés**.

Ha a híd be van kapcsolva, de nem érhető el, fent piros felkiáltójeles híd-ikon látszik. Kikapcsolt hídnál nincs jelzés. Gyári beállítású hídnál a kezdőlapon figyelmeztetés áll. Rákoppintva, PIN után nyílik a híd beállító oldala.

## Amit nem tud

- **A bekapcsológombot nem tudja letiltani**, ezt egyetlen alkalmazás sem tudja. Hosszan nyomva a telefon kikapcsolható. Segíthet egy tok, amely eltakarja a gombot.
- **Nem hívja magától a 112-t.** Azt a számot hívja, amelyet beállítasz.
- **A riasztáshoz térerő vagy internet kell.**
- **Nem orvosi eszköz, és nem felügyeleti szolgálat.** Nem pótolja, hogy valaki rendszeresen ránézzen.
- **Az SMS pénzbe kerülhet**, az előfizetés szerint.
- **Ugrókódos (rolling code) távirányítóval a híd nem működik.**
- **Kis kijelzőre, tabletre és fekvő módra még nincs igazítva.**

## Adatvédelem és bizalom

- Nincs szerver, nincs fiók, nincs analitika.
- Az app csak oda küld adatot, ahova a gondozó beállította: SMS, a saját Telegram-botja, a saját okosotthon-szervere, a helyi híd.
- A Telegram-token (a bot kulcsa), az okosotthon-jelszó (MQTT) és a gondozók adatai a telefonon tárolódnak. A rendszermentésből ki vannak zárva.
- A híd jelszava a telefonon és a hídon is megvan.
- Saját okosotthon-szervernél kapcsold be a titkosítást (TLS), ha az az otthonodon kívül van. Különben a jelszó nyíltan utazik.
- A forráskód nyílt, bárki elolvashatja. A tárolóban 450 unit teszt (automatikus ellenőrzés) van.

## Műszaki részletek

Haladóknak. Az alkalmazás root és rendszergazdai (device owner) jog nélkül fut.

<details>
<summary>Alapbeállítások és alsó sáv</summary>

| Beállítás | Alapból |
|---|---|
| Védett mód | be |
| Felső takaró csík (az értesítési sáv lehúzása ellen) | be |
| Három sarkos képernyőzár (három sarok megérintése) | be |
| Hívás-késleltetés a véletlen hívás ellen | ki |
| Hosszú gombnyomás mód remegő kézhez | ki |
| Véletlen érintés elleni védelem (közelségérzékelő) | ki |
| Rádiós híd | ki |

Más alkalmazásokban az alsó Vissza/Kezdőlap sáv lehet **nincs** (alap), **vékony** (a rendszer gombsávja helyén) vagy **nagy**. Itt állítod: Beállítások → Kezelés. Ugyanitt kérheted, hogy a Vissza sáv csak egy lépést menjen vissza.

A gondozói PIN sózott PBKDF2-HMAC-SHA256 formában tárolódik.

</details>

<details>
<summary>A beállítások menüfája</summary>

```
Beállítások
├── Hívás                SOS szám, automatikus fogadás/kihangosítás, hívás-késleltetés
├── Engedélyek megadása  minden hiányzó engedély egy végigkérésben
├── Kezelés              felső csík, alsó sáv, Vissza sáv viselkedése, billentyűzet,
│                        hosszú nyomás, görgetés, érintésvédelem, képernyőzár,
│                        zseblámpa, MMS-küldés
├── Rádiós gombok        híd be/ki, gombok betanítása, híd beállításai
└── Riasztások           gondozók, csatornák (Telegram, SMS, MQTT), események
```

</details>

<details>
<summary>Telegram, MQTT és kompakt mód</summary>

**Telegram** (saját, ingyenes bot kell):

1. Telegramon írj a **@BotFather**-nek: `/newbot`, adj nevet; kapsz egy **tokent**.
2. A tokent írd be: Riasztások → Telegram → bot token, majd ellenőrzés.
3. Minden gondozó küldjön egy üzenetet a botnak. Utána az adatlapján a chat ID a listából választható (kézzel is megadható).

Egy gondozóhoz több chat ID is tartozhat.

**MQTT** (pl. Home Assistant): egy JSON-üzenet a megadott témára, TLS-sel és jelszóval is.

**Kompakt mód:** teljes mondat helyett rövid kód. Állandó formátum, gépi feldolgozásra is: `[név ]KÓD[ részlet] ÓÓ:PP`, például `Nagyi AM 18% 14:32`.

</details>

<details>
<summary>Eseménykódok teljes táblázata</summary>

| Esemény | HU | EN | Alapból |
|---|---|---|---|
| Az akkumulátor merül | AM | BL | be |
| Az akkumulátor majdnem lemerült | AK | BC | be |
| Az akkumulátor feltöltődött | AT | BF | |
| Töltőre tették | TB | CI | |
| Levették a töltőről | TL | CO | |
| Nincs jel a rádiós hídtól | NJ | SL | be |
| A rádiós híd jele visszatért | JV | SR | be |
| A híd áramot vesztett ¹ | HA | BP | |
| A híd árama visszajött ¹ | HV | BR | |
| A híd akkumulátora merül ¹ | HM | BB | |
| A híd gyári beállításon van ² | GY | FD | be |
| Segítségkérés indult | SOS | SOS | be |
| Segítségkérés a rádiós gombbal | RS | RS | be |
| Megnyomták a rádiós gombot | RG | BT | |
| Nem fogadott hívás | NH | MC | |
| A telefon újraindult | UI | RB | be |
| A telefon kikapcsol | KI | SD | be |
| Megszakadt a Wi-Fi | WV | WL | |
| Visszajött a Wi-Fi | WJ | WR | |
| Repülő mód bekapcsolva | RM | AP | be |
| Repülő mód kikapcsolva | RK | AO | |
| Kikapcsolták az őrzőt | OK | GO | be |
| Belépés admin módba | AD | AD | |
| Hibás PIN-kód | RP | WP | |
| Próbaüzenet | TE | TE | mindig |

¹ A híd firmware-ének egy későbbi változata kell hozzá (tervben).
² A v2 firmware kell hozzá ([`esp8266/`](esp8266/README.md)).

A kódokat a [`core/alert/AlertEvent.kt`](app/src/main/java/hu/steintyqsou/grannylauncher/core/alert/AlertEvent.kt) rögzíti. Meglévő kódot **nem szabad átírni** (egy későbbi visszafordító alkalmazás ebből dolgozik), csak újat hozzáadni.

</details>

<details>
<summary>Rádiós híd: működés</summary>

```
 távirányító ~~433 MHz~~> [ESP8266 híd] ~~Wi-Fi / UDP~~> [telefon: Granny Launcher] -> művelet
```

A híd minden kódot közvetlenül a telefonnak címezve is elküld. Addig ismétli (legfeljebb 5-ször), amíg a telefon nem nyugtázza. Ez mérésből jött: alvó kijelzőnél a címzett csomagokból 4-ből 4 érkezett meg. A mindenkinek szórtakból körülbelül 8-ból 1.

</details>

<details>
<summary>Akkumulátor</summary>

Bekapcsolt rádiós hídnál a processzor alapból ébren marad, hogy a vészgomb megbízható legyen. Ez fogyaszt, ezért a telefont érdemes töltőn tartani. Ami csökkenti a fogyasztást:

- nincs „nagy teljesítményű” Wi-Fi-zár;
- multicast-zár csak megadott hídcím hiányában, gomb betanításakor és a `.local` név feloldásakor van;
- a vétel időtúllépés nélkül blokkol, így nincs másodpercenkénti ébredés;
- a `.local` név feloldása gyorsítótárazva van, nem fut minden jelentkezésnél;
- **Takarékos rádió-figyelés** (Beállítások → Rádiós gombok): a processzor elalhat, a jelentkezést a rendszer ébresztője indítja. Alapból ki van kapcsolva, mert mély alvásban a gomb késhet.

A többi figyelő (akku, töltő, Wi-Fi, repülő mód) a rendszer eseményeire vár, nem kérdezget.

</details>

<details>
<summary>Fordítás forrásból</summary>

A kész APK és a híd firmware-e a [legújabb kiadásnál](https://github.com/Steintyqsou/granny-launcher/releases/latest) van. A `rf-bridge-fw<verzió>.bin` a Wemos D1 mini hídra való ([építési segédlet](esp8266/README.md)).

Csomagnév: `hu.steintyqsou.grannylauncher`. JDK 17 és Android SDK (API 34) kell; minden mást a Gradle wrapper tölt le.

```powershell
.\selftest.ps1 -Apk
```

Az APK: `app\build\outputs\apk\debug\app-debug.apk`. Közvetlenül: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.

**Aláírt kiadás:** hozz létre a gyökérben egy `keystore.properties` fájlt (a `.gitignore` kizárja, soha ne kerüljön a tárolóba):

```properties
storeFile=C:/ut/a/kulcshoz/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Utána: `./gradlew :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.

A híd firmware-e: [esp8266/README.md](esp8266/README.md).

</details>

<details>
<summary>Szerkezet</summary>

```
app/src/main/java/hu/steintyqsou/grannylauncher/
  core/        tiszta Kotlin, Android nélkül — ezt fedik a unit tesztek
  core/alert/  riasztás: események, kódok, szöveg, beállítás, MQTT-csomagok
  alert/       riasztás küldése (SMS, Telegram, MQTT), telefon-figyelők
  data/        tartós beállítások
  guard/       az őrző (akadálymentesítési szolgáltatás) és a védett mód
  radio/       a 433 MHz-es híd figyelése UDP-n
  sms/         SMS/MMS fogadás és tárolás
  telephony/   hívás, névjegyek, híváslista, kihangosítás
  ui/          Activity, képernyők, adapterek
esp8266/       a rádiós híd firmware-e és építési segédlete (Wemos D1 mini)
design/        a felület tervezési forrása
```

</details>

<details>
<summary>Ütemterv</summary>

- [x] Riasztások: több gondozó, eseményenként kapcsolható, kompakt mód, SMS / Telegram / MQTT
- [x] Kapcsolható őrző-csíkok, vékony alsó sáv; Kamera a bemutatóban
- [x] Híd firmware v2: beállító weboldal, otthoni Wi-Fi, mDNS, gyári-állapot jelzés, nyugtázott kódok, fizikai gyári-visszaállító gomb
- [x] Rádiós gomb: alkalmazás megnyitása, üzenet több címzettnek több csatornán
- [ ] Szerkesztő mód: témák, színsémák, betűméret, csempeméret, görgethető csempefal, minden képernyő személyre szabása — alapból a mostani kinézet
- [ ] Rugalmas elrendezés más kijelzőméretekre (kis telefon, tablet, fekvő tájolás)
- [ ] Beállítások exportja és importja
- [ ] Híd firmware: áramszünet- és akkufigyelés
- [ ] Visszafordító alkalmazás a kompakt kódokhoz
- [ ] Rádiós gomb: több feladat egy gombra, és további akciók (pl. okosotthon-parancs)
- [ ] Videóhívás egy koppintással (pl. WhatsApp- vagy Telegram-hívás indítása csempéről)

</details>

## Felelősségkizárás

Ezt az alkalmazást és a rádiós hidat egy magánszemély fejleszti szabadidejében, jó szándékkal, de **mindenféle garancia nélkül**.

- **Nem orvosi eszköz, és nem segélyhívó szolgáltatás.** Nem helyettesíti a 112-t, a szakszerű ápolást, a felügyeleti szolgálatot vagy azt, hogy valaki rendszeresen ránézzen az idős emberre. Ne ez legyen az egyetlen módja a segítségkérésnek.
- **Bármi meghibásodhat:** a telefon lemerülhet, a hálózat kieshet, az Android vagy a gyártó energiatakarékossága leállíthatja a háttérfigyelést, egy SMS vagy Telegram-üzenet késhet vagy elveszhet, a rádiós gomb jele nem ér célba. **Próbáld ki rendszeresen** (Segítség gomb, Próbaüzenet, rádiós gomb), különösen telefonfrissítés után.
- **A használat a saját felelősséged.** A szerző nem felel semmilyen kárért, sérülésért, elmaradt segítségért, adatvesztésért vagy költségért (pl. SMS-díj), amely az alkalmazás vagy a híd használatából vagy működésképtelenségéből ered. A pontos jogi szöveg a [GPL-3.0 licenc](LICENSE) 15. és 16. pontja („Disclaimer of Warranty”, „Limitation of Liability”).
- **Beleegyezés:** a védett mód és a riasztások egy másik ember telefonját felügyelik. Csak az ő tudtával és beleegyezésével (vagy törvényes képviselője döntése alapján) telepítsd.
- **A rádiós híd házi építésű elektronika.** Az összeszerelés, a tápellátás és a rádiós előírások betartása (433 MHz-es ISM-sáv, csak vevő) az építő felelőssége. Csak szabványos, minőségi USB-tápegységet használj.
- A Telegram, a WhatsApp, az Android és a többi említett név a tulajdonosaik védjegye. A projekt nem kapcsolódik hozzájuk, és nem ők támogatják.

## Licenc

[GNU General Public License v3.0](LICENSE) (GPL-3.0). Szabadon használható, módosítható és továbbadható. Aki módosítva továbbadja, annak a forráskódot ugyanígy közzé kell tennie. Harmadik féltől származó összetevők: [THIRD_PARTY.md](THIRD_PARTY.md).
