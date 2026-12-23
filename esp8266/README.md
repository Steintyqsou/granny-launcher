# RF-híd — építési segédlet és firmware

A launcher **Rádiós gomb** funkciójának a másik fele. Egy Wemos D1 mini (ESP8266)
figyeli a 433 MHz-es távirányítókat, és minden vett kódot Wi-Fin (UDP) átad a
telefonnak. Saját Wi-Fi hálózatot nyit, vagy az otthoni routerre csatlakozik.

```
 távirányító  ~~433MHz~~>  [RF vevő]--D2-->[Wemos D1 mini]  ))) Wi-Fi
                                                  |  UDP 5005
                                                  v
                                    [Granny Launcher: RadioService] -> művelet
```

A telefon oldalát lásd: `app/src/main/java/hu/steintyqsou/grannylauncher/radio/`.

- [Alkatrészlista](#alkatrészlista)
- [Melyik távirányító jó?](#melyik-távirányító-jó)
- [Összeszerelés lépésről lépésre](#összeszerelés-lépésről-lépésre)
- [Firmware feltöltése](#firmware-feltöltése)
- [Első beállítás](#első-beállítás)
- [Kipróbálás](#kipróbálás)
- [Hibaelhárítás](#hibaelhárítás)
- [Gyári visszaállítás](#gyári-visszaállítás)
- [Protokoll (v2)](#protokoll-v2)

## Alkatrészlista

| Darab | Alkatrész | Megjegyzés |
|---|---|---|
| 1 | **Wemos D1 mini** (ESP8266) | Klónok is jók. USB-chipje többnyire CH340. |
| 1 | **433 MHz-es vevő**, ajánlott: **RXB6** (szuperheterodin) | Az olcsó XY-MK-5V is működik, de sokkal kisebb a hatótávja. |
| 1 | ~17,3 cm hosszú tömör vezeték | Antenna (a 433 MHz negyedhullám-hossza). |
| 1 | Nyomógomb (nem kötelező) | Gyári visszaállításhoz. |
| 1 | 433 MHz-es távirányító / vészgomb | Lásd lent, melyik jó. |
| 1 | USB-tápegység (5 V, ≥ 500 mA) + micro-USB kábel | Bármilyen régi telefontöltő megfelel. |
| — | Vezetékek, forrasztópáka, ón; doboz (műanyag!) | Fémdobozban az antenna nem működik. |

Szerszám: forrasztópáka. Próbapanellel (breadboard) forrasztás nélkül is
kipróbálható, de tartós használatra forraszd össze.

## Melyik távirányító jó?

A firmware az [rc-switch](https://github.com/sui77/rc-switch) könyvtárral olvas,
ami a **fix kódú** 433,92 MHz-es távirányítókat ismeri:

- **jó:** olcsó „learning code” / „fixed code” távirányítók, kulcstartós és
  nyakba akasztható vészgombok, vezeték nélküli csengőgombok, rádiós
  falikapcsolók, ajtónyitás-érzékelők (EV1527, PT2262, HT6P20 és hasonló chipek);
- **nem jó:** **ugrókódos** (rolling code, pl. KeeLoq) távirányítók, pl. autó- és
  garázskapu-nyitók: ezek minden nyomásra más kódot küldenek, így nem tanulhatók be;
- **nem jó:** 315 MHz-es vagy 868 MHz-es eszközök (más frekvencia).

Tipp: a távirányító dobozán vagy a leírásában keresd a „433 MHz” és az „EV1527”
vagy „learning code” kifejezést.

## Összeszerelés lépésről lépésre

### Bekötés

| Honnan | Hova (Wemos D1 mini) |
|---|---|
| Vevő **DATA** | **D2** (GPIO4) |
| Vevő **VCC** | **3V3** (RXB6-nál), lásd lent |
| Vevő **GND** | **G** |
| Nyomógomb egyik lába | **D5** (GPIO14) |
| Nyomógomb másik lába | **G** |
| Antenna | a vevő **ANT** forrasztási pontja |

```
          RXB6 vevő                       Wemos D1 mini
        +-----------+                   +---------------+
  ANT --| ANT       |                   |           3V3 |----+
        |       VCC |-------------------|---------------|----+
        |      DATA |-------------------| D2            |
        |       GND |-------------------| G             |
        +-----------+                   |               |
                         gomb           |               |
                    +----o  o-----------| D5            |
                    +-------------------| G             |
                                        +---------------+
                                              USB 5 V
```

**Tápfeszültség — figyelj rá:** az ESP8266 lábai hivatalosan 3,3 V-osak.

- Az **RXB6** 3,3 V-ról is megy: kösd a **3V3** lábra, így a DATA kimenete is 3,3 V-os.
- Ha olyan vevőd van, ami csak **5 V**-ról megy (pl. XY-MK-5V), a VCC-t kösd az
  **5V** lábra, a DATA és a D2 közé pedig tegyél feszültségosztót: DATA → 10 kΩ → D2,
  és D2 → 20 kΩ → G.

A **nyomógomb** nem kötelező: enélkül a gyári visszaállítás a beállító oldalon is
megy. Ellenállás nem kell hozzá (belső felhúzás van).

### Antenna

Forrassz egy **17,3 cm**-es tömör vezetéket a vevő ANT pontjára, és vezesd
egyenesen (vagy laza ívben). Antenna nélkül a hatótáv csak néhány méter, vele egy
átlagos lakást lefed. Ne tekerd fel szorosan, és ne vezesd fém mellett.

### Doboz és elhelyezés

- Műanyag dobozba tedd, az antenna lehet kívül is.
- Helyezd a lakás közepe táján, konnektor közelében, ahol a Wi-Fi is jó.
- Fogyasztás kb. 80 mA, a tápot hagyd folyamatosan bedugva.

## Firmware feltöltése

Három lehetőség, a legegyszerűbbtől:

### A) Kész fájl böngészőből (nem kell semmit telepíteni)

1. Töltsd le a `rf-bridge-fw<verzió>.bin` fájlt a [Releases](https://github.com/Steintyqsou/granny-launcher/releases) oldalról.
2. Dugd a Wemost USB-vel a számítógépbe. Ha Windows nem ismeri fel, telepítsd a
   **CH340** USB-meghajtót (a gyártó WCH oldaláról).
3. Nyisd meg Chrome-ban vagy Edge-ben az Espressif webes feltöltőjét:
   <https://espressif.github.io/esptool-js/>
4. **Connect** → válaszd ki a Wemos portját (pl. „USB-SERIAL CH340 (COM3)”).
5. Flash Address: **`0x0`**, File: a letöltött `.bin`, majd **Program**.
6. Ha kész, nyomd meg a Wemos RESET gombját (vagy húzd ki-be).

### B) Kész fájl esptool-lal (parancssor)

```bash
pip install esptool
esptool.py --port COM3 write_flash 0x0 rf-bridge-fw2.bin
```

(A portot cseréld a sajátodra: Windowson pl. `COM3`, Linuxon `/dev/ttyUSB0`.)

### C) Fordítás forrásból (Arduino IDE)

1. Telepítsd az [Arduino IDE](https://www.arduino.cc/en/software) 2.x-et.
2. File → Preferences → *Additional boards manager URLs*:
   `https://arduino.esp8266.com/stable/package_esp8266com_index.json`
3. Boards Manager: telepítsd az **esp8266** (3.x) csomagot.
4. Library Manager: telepítsd az **rc-switch** könyvtárat.
5. Nyisd meg az `esp8266/rf_bridge/rf_bridge.ino` fájlt (a `web.ino` vele együtt nyílik).
6. Board: **LOLIN(WEMOS) D1 R2 & mini**, Port: a Wemos portja → **Upload**.

Ugyanez `arduino-cli`-vel:

```bash
arduino-cli core install esp8266:esp8266 --additional-urls https://arduino.esp8266.com/stable/package_esp8266com_index.json
arduino-cli lib install rc-switch
arduino-cli compile --fqbn esp8266:esp8266:d1_mini --output-dir esp8266/build esp8266/rf_bridge
arduino-cli upload -p COM3 --fqbn esp8266:esp8266:d1_mini --input-dir esp8266/build esp8266/rf_bridge
```

Az Arduino IDE-vel jövő `arduino-cli` Windowson itt van:
`%LOCALAPPDATA%\Programs\Arduino IDE\resources\app\lib\backend\resources\arduino-cli.exe`.

## Első beállítás

A híd beállítása egy egyszerű weboldalon megy, mint egy routernél.

1. A híd gyárilag saját hálózatot nyit: **`RF-Bridge`**, jelszó **`rfbridge123`**.
2. A launcherben: Beállítások → Rádiós gombok → **Rádiós híd használata**: be.
3. Csatlakoztasd a telefont az `RF-Bridge` hálózatra, és gondozói módban nyisd meg:
   **Beállítások → Rádiós gombok → Híd beállításai → Beállító oldal megnyitása**.
   A telefon magától belép. Böngészőből is elérhető: `http://192.168.4.1/`
   (felhasználó: `admin`, jelszó: a híd jelszava).
4. Amíg a hídon semmit nem állítottak be, a launcher kezdőképernyőjén figyelmeztetés
   áll (a nagyinál is), és a gondozók riasztást kapnak (`GY` / `FD`). A figyelmeztetésre
   koppintva a launcher PIN-t kér, és utána nyitja meg az oldalt.
5. Az oldalon fentről lefelé, **mind nem kötelező**:
   - **Csatlakozás meglévő Wi-Fi hálózathoz** (router): koppints a hálózatra a listában,
     és írd be a jelszavát;
   - **a híd saját hálózatának neve** (alapból `RF-Bridge`);
   - **a híd neve** (pl. `nagyi-hid`, így `nagyi-hid.local` lesz a címe);
   - **admin jelszó** (a végén): ezzel lehet belépni az oldalra, és ez a saját hálózat
     Wi-Fi jelszava is.

   Bármelyik változtatás megszünteti a gyári állapotot (és a figyelmeztetést). A gyári
   jelszót ajánlott lecserélni, de nem kötelező. Utána: **Mentés és újraindítás**.
6. A híd újraindul. Otthoni hálózat megadásakor arra csatlakozik, és `nagyi-hid.local`
   néven érhető el. A launcher magától ezt állítja be címnek. **A telefon is legyen
   azon a hálózaton.**

Ha az otthoni hálózat 20 másodpercig nem érhető el, a saját `RF-Bridge` hálózat
visszakapcsol, így a híd mindig átállítható marad. Ha a kapcsolat megvan, a saját
hálózat 30 másodperc után lekapcsol.

## Kipróbálás

1. Beállítások → Rádiós gombok → **Program**. A képernyőn látszik,
   mikor jött utoljára életjel a hídtól (10 másodpercenként jön egy).
2. Nyomd meg a távirányító gombját: a Wemos kék LED-je felvillan, a képernyőn
   megjelenik a gomb kódja. Válaszd ki, mit csináljon.
3. Lépj ki a Program képernyőről, és nyomd meg újra: most már végrehajtja.
4. Húzd ki a híd tápját: kb. fél perc múlva a felső sávban megjelenik a piros
   felkiáltójeles híd-ikon (és ha be van kapcsolva, a gondozók `NJ` riasztást kapnak).

Soros monitor (115200 baud) mutatja a gépnevet, a „GYÁRI BEÁLLÍTÁS!” jelzést és
minden kiküldött csomagot:

```bash
arduino-cli monitor -p COM3 -c baudrate=115200
```

## Hibaelhárítás

| Tünet | Mit nézz meg |
|---|---|
| A számítógép nem látja a Wemost | CH340 meghajtó; csak töltésre jó (adatvezeték nélküli) USB-kábel. |
| Nem látszik az `RF-Bridge` hálózat | Tápellátás; nyomd meg a RESET-et; ha a híd otthoni Wi-Fire csatlakozott, a saját hálózata kikapcsol (ez rendben van). |
| Gombnyomásra nem villan a LED | Bekötés (DATA → D2), antenna, távirányító elem; ugrókódos vagy nem 433 MHz-es a távirányító. |
| A LED villan, de a telefon nem reagál | A telefon ugyanazon a hálózaton van-e; Beállítások → Rádiós gombok → Híd beállításai → **Híd keresése a hálózaton**; az akkumulátor-optimalizálás ki van-e kapcsolva. |
| Kijelző lezárva nem reagál | Akkumulátor-optimalizálás kikapcsolása a launchernek (a bevezető kéri); ne legyen bekapcsolva a „Takarékos rádió-figyelés”, amíg nem kell. |
| Kicsi a hatótáv | 17,3 cm-es antenna; RXB6 vevő; a híd ne legyen fém mellett vagy fémdobozban. |
| Elfelejtett jelszó | Gyári visszaállítás (lent). |

## Gyári visszaállítás

A beállító oldal alján, vagy a **D5-re kötött gombot 5 másodpercig nyomva tartva**.
Nyomás közben a kék LED világít, a visszaállításkor villog. Minden beállítás
törlődik: a hálózat újra `RF-Bridge`, a jelszó `rfbridge123`. (A Wemos saját RESET
gombja csak újraindít, nem töröl.)

## Protokoll (v2)

UDP, port `5005`, egy csomag = egy sor JSON.

Híd → telefon:

| Csomag | Mikor |
|---|---|
| `{"type":"rf","seq":12,"code":1234567,"bits":24,"protocol":1,"pulse":320,"uptime":98765}` | vett kód |
| `{"type":"hb","seq":13,"uptime":100000,"rx":12,"defaults":0}` | 10 mp-enként |
| `{"type":"pong","fw":2,"defaults":0,"mode":"sta","ssid":"…","rssi":-61,"name":"…","host":"…",…}` | `PING`-re, a küldőnek |

Gyári állapotban a pong `"msg":"default settings!"` mezőt is hoz.

Telefon → híd:

| Csomag | Hatás |
|---|---|
| `PING` | állapot + a telefon címének megjegyzése (30 perc) |
| `{"type":"ack","seq":12}` | kód nyugtázása |

**Nyugtázás:** a vett kódot a híd 300 ms-onként újraküldi a telefonnak (legfeljebb
5-ször), amíg `ack` nem jön. A telefon a sorszám alapján kiszűri az ismétlést.
Így a UDP csomagvesztése nem nyel el gombnyomást, és TCP-re sincs szükség.

**Beállító oldal:** HTTP, port 80 (`GET /`, `POST /save`, `POST /reset`), Basic belépés
`admin` + a híd jelszava. Nyelv: `?lang=en`, vagy a böngésző nyelve. Szándékosan sima
HTTP, mert helyi hálózaton megy, és az ESP8266 nem tud tanúsítványt.

**mDNS:** gépnév = a megadott név, ha nincs, `rfbridge-XXXXXX` (chip-azonosító).
Szolgáltatás: `_rfbridge._udp` (port 5005, TXT `fw=2`) és `_http._tcp` (port 80).

**Életjel:** a telefon 20 másodpercenként (takarékos módban percenként) `PING`-el.
Ha egymás után 3 jelentkezésre nem jön válasz, a gondozók `NJ` / `SL` riasztást kapnak,
a visszatérésről pedig `JV` / `SR` riasztást.

### Miért küld címzetten is?

Ez **mérés** eredménye. Alvó kijelzőnél az Android hardveres csomagszűrőt tölt a
Wi-Fi chipbe, és az eldobja a **szórt** (broadcast) csomagokat, akkor is, ha az app
ébrentartó zárat, Wi-Fi-zárat és multicast-zárat is tart. 80 másodperces mérés alvó
kijelzővel:

| Csomag | Küldés | Megérkezett |
|---|---|---|
| `pong` | **címzett** | 4 / 4 |
| `hb` életjel | **szórt** | 1 / ~8 |

Ezért a híd megjegyzi a `PING`-gel jelentkező telefon címét (30 perc
érvényesség), és minden kódot a broadcast **mellett** közvetlenül neki is
elküld az 5005-ös portra.

## Tervben

- Áramszünet- és akkufigyelés (5 V-érzékelés) → `BRIDGE_POWER_LOST`,
  `BRIDGE_POWER_RESTORED`, `BRIDGE_BATTERY_LOW` csomag a telefonnak.
