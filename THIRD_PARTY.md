# Harmadik féltől származó összetevők / Third-party components

A Granny Launcher (magyarul: Nagyi Launcher) saját kód. Az alábbi könyvtárakat
**függőségként** használja, forráskódjuk nincs bemásolva a projektbe.

## Android-alkalmazás (futásidőben az APK-ban)

| Összetevő | Verzió | Mire kell | Licenc |
|---|---|---|---|
| AndroidX Core (core-ktx) | 1.12.0 | alap segédfüggvények, FileProvider | Apache 2.0 |
| AndroidX AppCompat | 1.6.1 | téma, nyelvváltás | Apache 2.0 |
| AndroidX Fragment (fragment-ktx) | 1.6.2 | képernyők | Apache 2.0 |
| AndroidX Lifecycle (viewmodel, livedata, runtime) | 2.7.0 | állapot, korutinok életciklusa | Apache 2.0 |
| AndroidX RecyclerView | 1.3.2 | listák | Apache 2.0 |
| AndroidX ConstraintLayout | 2.1.4 | elrendezés | Apache 2.0 |
| AndroidX ExifInterface | 1.3.7 | fotók tájolása | Apache 2.0 |
| AndroidX CameraX (core, camera2, lifecycle, video, view) | 1.3.4 | saját kamera | Apache 2.0 |
| Material Components for Android | 1.11.0 | téma alapok | Apache 2.0 |
| ZXing core | 3.5.3 | QR-kód a bemutatóban | Apache 2.0 |
| Kotlin standard library, kotlinx-coroutines | 1.9.22 / 1.7.x | nyelv, háttérmunka | Apache 2.0 |

## Csak a fejlesztéshez (nem kerül az APK-ba)

| Összetevő | Verzió | Mire kell | Licenc |
|---|---|---|---|
| JUnit | 4.13.2 | unit tesztek | EPL 1.0 |
| org.json | 20240303 | a JSON-feldolgozás tesztelése JVM-en | Public Domain |
| kotlinx-coroutines-test | 1.7.3 | tesztek | Apache 2.0 |
| Android Gradle Plugin | 8.2.2 | build | Apache 2.0 |
| Gradle (wrapper) | 8.5 | build | Apache 2.0 |

## Rádiós híd firmware (`esp8266/`)

| Összetevő | Mire kell | Licenc |
|---|---|---|
| ESP8266 Arduino core (benne ESP8266WiFi, ESP8266WebServer, ESP8266mDNS, EEPROM) | Wi-Fi, UDP, beállító weboldal, mDNS, beállítás tárolása | LGPL 2.1 |
| rc-switch (Suat Özgür) | 433 MHz-es kódok vétele | LGPL 2.1 |

## Külső szolgáltatások (csak ha a felhasználó bekapcsolja)

| Szolgáltatás | Mire | Megjegyzés |
|---|---|---|
| Telegram Bot API (`api.telegram.org`) | riasztás Telegramon | a bot tokenje csak a telefonon tárolódik |
| MQTT bróker (a felhasználóé) | riasztás MQTT-n | saját, könyvtár nélküli MQTT 3.1.1 kliens (`core/alert/MqttPackets.kt`) |

## Saját megvalósítás, könyvtár helyett

- **MQTT kliens** — csak CONNECT / PUBLISH (QoS 1) / DISCONNECT kell, egy teljes
  kliens fölösleges függőség és akkuhasználat lenne.
- **PBKDF2 a PIN-hez** — a `PBKDF2WithHmacSHA256` csak Android 8-tól van.
- **mDNS-lekérdezés** (`core/Mdns.kt`) — a híd `.local` nevének feloldása.
- **MMS PDU** (`core/MmsPdu.kt`) — képes üzenetek küldése és fogadása.

A felület terve a projekt saját Claude Design exportjából készült (`design/`).
