# Granny Launcher (Nagyi Launcher)

Idősbarát telefon-launcher Androidra, Kotlinban. Óriási csempék, erős kontraszt,
egyszerű képernyők: **Segítség (SOS)**, **Telefon**, **Üzenetek**, és amit a gondozó
még a kezdőlapra tesz. **Rendszergazdai jog nélkül** zárja be a felhasználót a
launcherbe: egy akadálymentesítési „őrző” takarja le a rendszersávokat, és hozza
vissza a launchert, ha más alkalmazás nyílna meg.

Opcionális kiegészítő: egy **rádiós vészgomb** (bármilyen olcsó 433 MHz-es
távirányító) egy házilag összerakható, néhány ezer forintos **ESP8266 Wi-Fi híddal**,
valamint **riasztások a gondozóknak** SMS-ben, Telegramon vagy MQTT-n.

*An elderly-friendly Android launcher with a protected mode that needs no device-owner
rights, a 433 MHz radio panic button via a DIY ESP8266 Wi-Fi bridge, and caregiver
alerts over SMS, Telegram or MQTT. UI in Hungarian and English. See the
[English summary](#english-summary) below.*

- Csomagnév: `hu.steintyqsou.grannylauncher`
- Android 7.0 (API 24) és újabb
- Nyelvek: magyar, angol (a bevezetőben választható)
- Licenc: [GPL-3.0](LICENSE)

## Tartalom

- [Letöltés](#letöltés)
- [Kinek szól, mit tud?](#kinek-szól-mit-tud)
- [Funkciók részletesen](#funkciók-részletesen)
- [Telepítés és első beállítás](#telepítés-és-első-beállítás)
- [Használat: nagyi és gondozó](#használat-nagyi-és-gondozó)
- [Rádiós vészgomb](#rádiós-vészgomb)
- [Riasztások](#riasztások)
- [Akkumulátor](#akkumulátor)
- [Adatvédelem](#adatvédelem)
- [Fordítás forrásból](#fordítás-forrásból)
- [Szerkezet](#szerkezet)
- [Ütemterv](#ütemterv)
- [Licenc](#licenc)
- [English summary](#english-summary)

## Letöltés

A kész APK és a híd firmware-e a **[Releases](https://github.com/Steintyqsou/granny-launcher/releases)** oldalon található.

- `granny-launcher-<verzió>.apk` — a telefonra (telepítéshez engedélyezni kell az
  „ismeretlen forrásból” telepítést).
- `rf-bridge-fw<verzió>.bin` — a Wemos D1 mini hídra (lásd az
  [építési segédletet](esp8266/README.md)).

## Kinek szól, mit tud?

Azoknak, akiknek egy átlagos okostelefon túl bonyolult: sok ikon, apró gombok,
véletlenül megnyíló menük, felugró értesítések. A Granny Launcher a telefont egy
**egyszerű, nagygombos készülékké** alakítja, amelyből a felhasználó nem tud
véletlenül „kimenni”. A gondozó (családtag, segítő) PIN-kóddal mindent beállíthat,
és távolról is értesülhet a fontos eseményekről.

Két szerep van:

| Szerep | Mit lát, mit tehet |
|---|---|
| **Nagyi** (felhasználó) | Kezdőlap nagy csempékkel, hívás, üzenet, SOS, kamera, galéria. A beállításokhoz nem fér hozzá. |
| **Gondozó** (admin mód, PIN után) | Csempék szerkesztése, minden beállítás, engedélyezett alkalmazások, rádiós gombok, riasztások, a híd beállítása. |

## Funkciók részletesen

**Kezdőlap**
- Csempék: Segítség, Telefon, Üzenetek, Kamera, Galéria, Zseblámpa, bármely
  engedélyezett alkalmazás, gyorshívó névjegy.
- Szerkesztés admin módban: sorrend, felirat, szín, méret, több oldal.
- A Kamerát a bemutató ajánlja fel; később bármikor felvehető vagy levehető.
- Felső sáv: óra, Wi-Fi, térerő, akku. Ha a rádiós híd be van kapcsolva, de nem
  érhető el, piros felkiáltójeles híd-ikon is.

**Védett mód (őrző)**
- Rendszergazdai (device owner) jog nélkül, akadálymentesítési szolgáltatással.
- Más alkalmazás csak akkor nyílhat meg, ha a gondozó engedélyezte; különben a
  launcher visszajön.
- Kapcsolható felső takaró csík (az értesítési sáv lehúzása ellen).
- Alsó Vissza/Kezdőlap sáv más alkalmazásokban: **nincs** (alap), **vékony** (a
  rendszer gombsávja helyén) vagy **nagy**. Beállítások → Kezelés.
- Egyszerű képernyőzár (három sarok megérintése), véletlen érintés elleni védelem
  (közelségérzékelő), hosszú gombnyomás mód remegő kézhez.

**Telefon és üzenetek**
- Saját hívásfelület (alapértelmezett telefon-app): óriási Fogadás/Bontás gombok,
  automatikus fogadás és kihangosítás, hívás-késleltetés a véletlen hívás ellen.
- Üzenetek (alapértelmezett SMS-app) nagy betűkkel, MMS-képekkel.
- Saját nagy gombos billentyűzet; a telefoné is választható.

**Navigáció**
- A piros **Vissza** sáv alapból mindig a kezdőlapra visz. Beállítható, hogy egy
  lépést lépjen vissza (Beállítások → Kezelés). A beágyazott menükben a cím előtti
  kis **‹** nyíl lép egyet vissza.

## Telepítés és első beállítás

1. Töltsd le az APK-t a [Releases](https://github.com/Steintyqsou/granny-launcher/releases) oldalról, és telepítsd.
2. Indítsd el. A **bevezető** végigvezet:
   - nyelv kiválasztása;
   - alapértelmezett **kezdőképernyő** (válaszd a Nagyi Launchert, és „Mindig”);
   - alapértelmezett **telefon-** és **SMS-alkalmazás**;
   - az **őrző** bekapcsolása (Akadálymentesítés → Nagyi Launcher);
   - az **akkumulátor-optimalizálás** kikapcsolása (különben a rendszer leállíthatja
     a háttérfigyelést);
   - a **PIN-kód** megadása a gondozói módhoz.
3. Gondozói módban állítsd be:
   - **SOS szám** (Beállítások → Hívás), enélkül a Segítség gomb nem működik;
   - a kezdőlap csempéit (ceruza ikon);
   - ha kell: **riasztások** és **rádiós gomb** (lent).

## Használat: nagyi és gondozó

**Belépés gondozói (admin) módba:** tartsd nyomva **3 másodpercig az órát** a
kezdőlapon, vagy nyomd egyszerre a **hangerő fel + le** gombot 3 másodpercig → PIN.
Admin módban a kezdőlapon megjelenik a fogaskerék (beállítások), a ceruza
(szerkesztés), a lakat (kilépés admin módból) és a ház (másik kezdőképernyő).
Az admin mód magától véget ér, ha a telefon elalszik.

**A beállítások felépítése:**

```
Beállítások
├── Hívás                SOS szám, automatikus fogadás/kihangosítás, hívás-késleltetés
├── Engedélyek megadása  minden hiányzó engedély egy végigkérésben
├── Kezelés              felső csík, alsó sáv, Vissza sáv viselkedése, billentyűzet,
│                        hosszú nyomás, görgetés, érintésvédelem, képernyőzár
├── Rádiós gombok        híd be/ki, gombok betanítása, híd beállításai
└── Riasztások           gondozók, csatornák (Telegram, SMS, MQTT), események
```

## Rádiós vészgomb

Egy olcsó 433 MHz-es távirányító (kulcstartó, nyakba akasztható vészgomb,
falikapcsoló) bármelyik gombja **műveletet** indíthat a telefonon, akkor is, ha a
telefon a másik szobában van, lezárt kijelzővel.

```
 távirányító ~~433 MHz~~> [ESP8266 híd] ~~Wi-Fi / UDP~~> [telefon: Granny Launcher] -> művelet
```

**Műveletek:** SOS-hívás, gyorshívás, hívás fogadása, hívás bontása, **alkalmazás
megnyitása**, **üzenet küldése** egyszerre több címzettnek SMS-ben, Telegramon
és/vagy MQTT-n.

**Beállítás:**
1. Építsd meg a hidat: **[építési segédlet](esp8266/README.md)**.
2. Beállítások → Rádiós gombok → **Rádiós híd használata**: be.
3. Beállítások → Rádiós gombok → **Program**: nyomd meg a távirányító gombját, és
   válaszd ki, mit csináljon.
4. Egy már betanított gombnál: **Módosít** (címzettek, szöveg, szám, app),
   **Más feladat** (minden lecserélődik), **Törlés**.

Kikapcsolt hídnál semmi nem jelez miatta. Bekapcsolva a launcher folyamatosan
keresi, és ha nem éri el, a felső sávban piros felkiáltójeles híd-ikon látszik.
Amíg a híd gyári beállításon van, a kezdőlapon figyelmeztetés áll; koppintásra PIN
után nyílik meg a híd beállító oldala.

## Riasztások

Beállítások → **Riasztások** (csak admin módban).

- **Több gondozó**, és **mindegyik minden bekapcsolt riasztást megkap**. Kézbesítés
  gondozónként: **interneten** (Telegram, akár több chat ID-ra), és ha az nem megy,
  **SMS**-ben (alap). Választható még: **csak SMS**, vagy **Telegram és SMS is**.
  Egyik mező sem kötelező.
- **Telegram**: saját bot kell hozzá (ingyenes):
  1. Telegramon írj a **@BotFather**-nek: `/newbot`, adj nevet; kapsz egy **tokent**.
  2. A tokent írd be: Riasztások → Telegram → bot token, majd ellenőrzés.
  3. Minden gondozó küldjön egy üzenetet a botnak; utána a gondozó adatlapján a chat
     ID a listából kiválasztható (kézzel is megadható).
- **MQTT** (pl. Home Assistant): egy JSON-üzenet a megadott témára, TLS-sel és
  jelszóval is.
- **Minden esemény külön kapcsolható.**
- **Kompakt mód**: teljes mondat helyett rövid kód. Formátum (állandó, gépi
  feldolgozásra is): `[név ]KÓD[ részlet] ÓÓ:PP`, például `Nagyi AM 18% 14:32`.
- **Próbaüzenet** gomb: minden csatorna egyszerre ellenőrizhető.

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

A kódokat a [`core/alert/AlertEvent.kt`](app/src/main/java/hu/steintyqsou/grannylauncher/core/alert/AlertEvent.kt)
rögzíti. Meglévő kódot **nem szabad átírni** (egy későbbi visszafordító alkalmazás ebből
dolgozik), csak újat hozzáadni.

## Akkumulátor

A rádió-figyelés úgy készült, hogy ne merítse a telefont:

- nincs „nagy teljesítményű” Wi-Fi-zár, és multicast-zár is csak akkor van, ha nincs
  megadva hídcím;
- a vétel időtúllépés nélkül blokkol, így nincs másodpercenkénti ébredés;
- a `.local` név feloldása gyorsítótárazva, nem minden jelentkezésnél;
- **Takarékos rádió-figyelés** (Beállítások → Rádiós gombok): a processzor elalhat,
  a jelentkezést a rendszer ébresztője indítja.

A többi figyelő (akku, töltő, Wi-Fi, repülő mód) a rendszer eseményeire vár, nem kérdezget.

## Adatvédelem

- Nincs szerver, nincs fiók, nincs analitika. Az app csak oda küld adatot, ahova a
  gondozó beállította (SMS, a saját Telegram-botja, a saját MQTT-brókere, a helyi híd).
- A Telegram-token, az MQTT-jelszó, a híd jelszava és a gondozók adatai **csak a
  telefonon** tárolódnak, és a rendszermentésből (backup) is ki vannak zárva.

## Fordítás forrásból

JDK 17 és Android SDK (API 34) kell; minden mást a Gradle wrapper tölt le.

```powershell
.\selftest.ps1 -Apk
```

Az APK: `app\build\outputs\apk\debug\app-debug.apk`. Közvetlenül:
`./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.

**Aláírt kiadás:** hozz létre a gyökérben egy `keystore.properties` fájlt (a
`.gitignore` kizárja, soha ne kerüljön a tárolóba):

```properties
storeFile=C:/ut/a/kulcshoz/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Utána: `./gradlew :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.

A híd firmware-e: [esp8266/README.md](esp8266/README.md).

## Szerkezet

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

## Ütemterv

- [x] Riasztások: több gondozó, eseményenként kapcsolható, kompakt mód, SMS / Telegram / MQTT
- [x] Kapcsolható őrző-csíkok, vékony alsó sáv; Kamera a bemutatóban
- [x] Híd firmware v2: beállító weboldal, otthoni Wi-Fi, mDNS, gyári-állapot jelzés,
  nyugtázott kódok, fizikai gyári-visszaállító gomb
- [x] Rádiós gomb: alkalmazás megnyitása, üzenet több címzettnek több csatornán
- [ ] Szerkesztő mód: témák, színsémák, betűméret, csempeméret, görgethető csempefal,
  minden képernyő személyre szabása — alapból a mostani kinézet
- [ ] Rugalmas elrendezés más kijelzőméretekre (kis telefon, tablet, fekvő tájolás)
- [ ] Beállítások exportja és importja
- [ ] Híd firmware: áramszünet- és akkufigyelés
- [ ] Visszafordító alkalmazás a kompakt kódokhoz
- [ ] Rádiós gomb: több feladat egy gombra, és további akciók (pl. okosotthon-parancs)
- [ ] Videóhívás egy koppintással (pl. WhatsApp- vagy Telegram-hívás indítása csempéről)

## Licenc

[GNU General Public License v3.0](LICENSE). Szabadon használható, módosítható és
továbbadható; aki módosítva továbbadja, annak a forráskódot is ugyanígy közzé kell
tennie. Harmadik féltől származó összetevők: [THIRD_PARTY.md](THIRD_PARTY.md).

## English summary

**Granny Launcher** turns an Android phone (7.0+) into a simple, big-button device
for elderly users.

- **Home screen** with huge tiles: SOS, Phone, Messages, Camera, Gallery, Flashlight,
  allowed apps, speed-dial contacts. Editable by the caregiver.
- **Protected mode without device-owner rights**: an accessibility "guard" blocks
  other apps and the system bars; only caregiver-approved apps can open.
- **Own dialer and SMS app** with large controls, auto-answer and speakerphone,
  outgoing-call delay against accidental calls.
- **Caregiver mode** behind a PIN (hold the clock for 3 s, or volume up + down).
- **Radio panic button**: any cheap 433 MHz remote → DIY ESP8266 Wi-Fi bridge
  (a few dollars in parts) → the phone runs an action: SOS call, speed dial,
  answer/hang up, open an app, or send a message to several recipients over
  SMS/Telegram/MQTT. Bridge build guide: [esp8266/README.md](esp8266/README.md)
  (Hungarian; the bridge's own setup page is bilingual).
- **Caregiver alerts** (battery, SOS, missed calls, reboot, guard disabled, bridge
  offline, …) via SMS, a Telegram bot or MQTT, with a fixed compact code format.
- No servers, no accounts, no analytics. Secrets stay on the phone.

License: GPL-3.0.
