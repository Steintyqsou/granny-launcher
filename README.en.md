# Granny Launcher (Nagyi Launcher)

[Magyar](README.md) · **English**

A big-button home screen for an elderly person's existing phone. Hard to leave by accident.

**[Download (latest release)](https://github.com/Steintyqsou/granny-launcher/releases/latest)** · free · Android 7.0 or newer · no need to hack the phone

## The problem, and what changes

Granny touches something and lands in an unfamiliar menu. If something is wrong right then, she may not manage to call for help. With this app she sees large tiles: Help, Phone, Messages, and whatever else you add. If an app you have not allowed comes up, the home screen returns. Your PIN protects the settings.

## What it looks like

<table>
<tr>
<td align="center"><img src="docs/screenshots/en-home.png" width="230" alt="Home screen with clock and Help, Camera, Phone and Messages tiles"><br><b>Home screen</b><br>Only what she needs</td>
<td align="center"><img src="docs/screenshots/en-help.png" width="230" alt="Call for help: countdown, Call now and Back buttons"><br><b>Help</b><br>Counts down, then calls</td>
<td align="center"><img src="docs/screenshots/en-incoming-call.png" width="230" alt="Incoming call with green Answer and red Decline buttons"><br><b>Incoming call</b><br>Green answers, red declines</td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/en-phone.png" width="230" alt="Contacts in large text with large scroll buttons"><br><b>Phone</b><br>Large names, large scroll buttons</td>
<td align="center"><img src="docs/screenshots/en-messages.png" width="230" alt="Message list in large text"><br><b>Messages</b><br>Who wrote what, at a glance</td>
<td align="center"><img src="docs/screenshots/en-caregiver-home.png" width="230" alt="Home screen in caregiver mode with four extra icons"><br><b>Caregiver mode</b><br>Four new icons after the PIN</td>
</tr>
</table>

Taken on a real phone. The names, numbers and messages are made up.

- **Red tile (Help):** calls for help.
- **Round lamp button:** flashlight.
- **Grey square:** turns the screen off, instead of the power button.
- **Red number on a tile:** how many people's calls were missed, or how many messages are unread.
- **If the home screen has several pages,** the **Previous** and **Next** buttons at the bottom move between them.

## What it does

**For Granny**

- Large, high-contrast tiles: Help, Phone, Messages, Camera, Gallery, Flashlight, speed-dial contacts, allowed apps.
- The introductory tour offers the Camera. You can add or remove it at any time.
- Huge call buttons: Answer, Decline, Hang up.
- For contacts you choose, the phone answers after 10 seconds, on speaker.
- Messages in large text, with pictures (MMS). Its own large keyboard, or the phone's.
- By default, the red **Back** bar returns to the home screen. In menus, the **‹** arrow beside the title goes back one step.
- The top bar shows the clock, Wi-Fi, signal and battery.
- After waking the phone, three numbered corners must be touched in order: 1, 2, 3. This protects against accidental taps.
- Works in Hungarian and English.

**For the caregiver**

- You decide what can be opened. That is what protected mode is for.
- The "guard", an accessibility service on the phone, keeps protected mode running.
- The guard watches which app is in front. It blocks the Recents, Menu and Assistant buttons.
- It does not read what is in windows or what is typed.
- You arrange the home screen: order, labels, colours, size, several pages.
- You can be alerted when something is wrong.

## When she presses the Help button

1. A 10-second countdown starts. If it was a mistake, **Back** stops it.
2. **Call now** places the call at once.
3. The phone calls the **one** SOS number you entered, on speaker.
4. Caregivers also get an alert, if you have set them up. This is on by default.

> **Without an SOS number, the button does not call.** It does not call 112 on its own.

## Installing

1. On the phone, download the installer file `granny-launcher-<version>.apk` from the [latest release](https://github.com/Steintyqsou/granny-launcher/releases/latest).
2. Install it. You need to allow installing from "unknown sources".
3. Open it and follow the **setup guide**:
   - language (Hungarian or English);
   - caregiver **PIN**;
   - **permissions**;
   - default **home screen** (choose Granny Launcher and "Always");
   - default **phone** and **SMS app**;
   - turn on the **guard** (Accessibility → Granny Launcher guard);
   - turn off **battery optimisation**, otherwise the system may stop the background monitoring;
   - **SOS number**.
4. A short tour then shows you the screens. You can close it at any time with the X.

**Can't turn on the guard?** On Android 13 and later, this can happen with apps installed from a browser ("Restricted setting"). To unlock: Settings → Apps → Granny Launcher → ⋮ → Allow restricted settings. Menu names vary between manufacturers.

### Entering caregiver mode

Hold **the clock** on the home screen for **3 seconds**. Or hold **volume up and down** together for 3 seconds. Then enter the PIN.

Four icons then appear:

- **gear:** settings;
- **pencil:** edit the home screen;
- **padlock:** return to protected mode;
- **house:** turns protected mode off and switches to the phone's own home screen.

Caregiver mode ends by itself when the phone goes to sleep.

The pencil lets you arrange the home screen. Drag the buttons into order, tap one to edit it:

<img src="docs/screenshots/en-edit-home.png" width="230" alt="Home screen editor: button order, New button, Rows per page">

First check the **SOS number** (Settings → Calls), then the home screen tiles. Set up alerts and the radio button if you need them.

## Alerts for the family

Settings → **Alerts** (caregiver mode only).

<img src="docs/screenshots/en-alerts.png" width="230" alt="Alerts menu: sending on or off, Caregivers, Events, Telegram, MQTT">

- For example: low battery (20% and 10% by default), a call for help, the guard being turned off.
- You can add several caregivers. Each gets every alert that is turned on.
- By default, alerts go over the internet (Telegram). If that fails, they go by SMS.
- For each caregiver you can instead choose SMS only, or both. No field is compulsory.
- Alerts can also go to a smart-home system (see the technical details).
- Every event can be switched on or off separately.
- **Send test message** tries every delivery method at once.

## Radio panic button (optional)

Useful when the phone is in another room. You need:

- a cheap 433 MHz remote (key fob, pendant button or wall switch);
- a home-built Wi-Fi "bridge" (ESP8266 chip), a few dollars in parts.

The button works even with the screen locked. For this, the app must be exempt from battery optimisation.

> An SOS from the radio button **calls immediately**, on speaker, with no countdown. This is deliberate.

A button can: call SOS, speed dial, answer or hang up, or open an app. It can also send a message to several recipients at once (SMS, Telegram, smart home).

1. Build the bridge: **[build guide](esp8266/README.md)** (in Hungarian; the bridge's own setup page is bilingual).
2. Settings → Radio buttons → **Use the radio bridge**: on.
3. In the same place, **Program**: press the remote's button and choose its task.
4. Later: **Change** (recipients, text, number, app), **Other task** (replaces everything) or **Delete**.

If the bridge is turned on but unreachable, a bridge icon with a red exclamation mark appears at the top. There is no warning when the bridge is turned off. While the bridge has factory settings, the home screen shows a warning. Tap it and enter the PIN to open the bridge's setup page.

## What it cannot do

- **It cannot disable the power button.** No app can. A long press can switch the phone off. A case that covers the button may help.
- **It does not call 112 on its own.** It calls the number you set.
- **Alerts need mobile signal or internet.**
- **It is not a medical device or a monitoring service.** It does not replace someone checking in regularly.
- **SMS may cost money**, depending on the phone plan.
- **The bridge does not work with rolling-code remotes.**
- **It is not yet adapted to small screens, tablets or landscape.**

## Privacy and trust

- No server, no accounts, no analytics.
- The app sends data only where the caregiver has set it to: SMS, their own Telegram bot, their own smart-home server, the local bridge.
- The Telegram token (the bot's key), the smart-home (MQTT) password and caregiver details are stored on the phone. They are excluded from system backups.
- The bridge password is stored on both the phone and the bridge.
- If your own smart-home server is outside your home, turn on encryption (TLS). Otherwise the password travels unprotected.
- The source code is open for anyone to read. The repository contains 450 unit tests (automated checks).

## Technical details

For advanced users. The app runs without root or device-owner rights.

<details>
<summary>Default settings and bottom bar</summary>

| Setting | Default |
|---|---|
| Protected mode | on |
| Top cover strip (stops the notification shade being pulled down) | on |
| Three-corner screen lock (touch three corners) | on |
| Call delay against accidental calls | off |
| Long press mode for shaky hands | off |
| Accidental touch guard (proximity sensor) | off |
| Radio bridge | off |

In other apps, the bottom Back/Home bar can be **none** (default), **thin** (in place of the system button bar) or **large**. Set it under Settings → Handling. There you can also make the Back bar go back just one step.

The caregiver PIN is stored as salted PBKDF2-HMAC-SHA256.

</details>

<details>
<summary>Settings menu tree</summary>

```
Settings
├── Calls              SOS number, auto answer/speaker, call delay
├── Grant permissions  all missing permissions in one run
├── Handling           top strip, bottom bar, Back bar behaviour, keyboard,
│                      long press, scrolling, touch guard, screen lock,
│                      flashlight, MMS sending
├── Radio buttons      bridge on/off, teaching buttons, bridge settings
└── Alerts             caregivers, channels (Telegram, SMS, MQTT), events
```

</details>

<details>
<summary>Telegram, MQTT and compact messages</summary>

**Telegram** (you need your own free bot):

1. On Telegram, message **@BotFather**: `/newbot`, give it a name; you receive a **token**.
2. Enter the token: Alerts → Telegram → bot token, then check it.
3. Each caregiver sends the bot a message. Their chat ID can then be picked from the list on their page (or typed in).

One caregiver can have several chat IDs.

**MQTT** (e.g. Home Assistant): a JSON message to the topic you set, with TLS and password if wanted.

**Compact message:** a short code instead of a full sentence. The format is fixed, so machines can read it: `[name ]CODE[ detail] HH:MM`, for example `Nagyi AM 18% 14:32`.

</details>

<details>
<summary>Full table of event codes</summary>

| Event | HU | EN | Default |
|---|---|---|---|
| Battery running low | AM | BL | on |
| Battery almost empty | AK | BC | on |
| Battery fully charged | AT | BF | |
| Put on the charger | TB | CI | |
| Taken off the charger | TL | CO | |
| No signal from the radio bridge | NJ | SL | on |
| Radio bridge signal is back | JV | SR | on |
| Bridge lost power ¹ | HA | BP | |
| Bridge power is back ¹ | HV | BR | |
| Bridge battery running low ¹ | HM | BB | |
| Bridge has factory settings ² | GY | FD | on |
| Call for help started | SOS | SOS | on |
| Call for help from the radio button | RS | RS | on |
| Radio button pressed | RG | BT | |
| Missed call | NH | MC | |
| Phone restarted | UI | RB | on |
| Phone shutting down | KI | SD | on |
| Wi-Fi lost | WV | WL | |
| Wi-Fi back | WJ | WR | |
| Aeroplane mode on | RM | AP | on |
| Aeroplane mode off | RK | AO | |
| Guard turned off | OK | GO | on |
| Caregiver mode entered | AD | AD | |
| Wrong PIN | RP | WP | |
| Test message | TE | TE | always |

¹ Needs a later version of the bridge firmware (planned).
² Needs firmware v2 ([`esp8266/`](esp8266/README.md)).

The codes are defined in [`core/alert/AlertEvent.kt`](app/src/main/java/hu/steintyqsou/grannylauncher/core/alert/AlertEvent.kt). An existing code **must not be changed** (a future decoder app relies on them); only new ones may be added.

</details>

<details>
<summary>How the radio bridge works</summary>

```
 remote ~~433 MHz~~> [ESP8266 bridge] ~~Wi-Fi / UDP~~> [phone: Granny Launcher] -> action
```

The bridge also sends every code addressed directly to the phone. It repeats it (up to 5 times) until the phone acknowledges. This came from measurement: with the screen asleep, 4 of 4 addressed packets arrived. Of broadcast packets, about 1 in 8 did.

</details>

<details>
<summary>Battery</summary>

With the radio bridge on, the processor stays awake by default so the panic button is reliable. This uses power, so keep the phone on charge. What reduces the drain:

- no "high performance" Wi-Fi lock;
- a multicast lock only when no bridge address is set, while teaching a button, and while resolving the `.local` name;
- reception blocks without a timeout, so there is no wake-up every second;
- the `.local` name lookup is cached, not repeated at every check-in;
- **Power-saving radio listening** (Settings → Radio buttons): the processor may sleep, and a system alarm triggers the check-in. Off by default, because in deep sleep the button may react late.

The other monitors (battery, charger, Wi-Fi, aeroplane mode) wait for system events rather than polling.

</details>

<details>
<summary>Building from source</summary>

The ready-made APK and bridge firmware are in the [latest release](https://github.com/Steintyqsou/granny-launcher/releases/latest). `rf-bridge-fw<version>.bin` is for the Wemos D1 mini bridge ([build guide](esp8266/README.md)).

Package name: `hu.steintyqsou.grannylauncher`. You need JDK 17 and the Android SDK (API 34); the Gradle wrapper downloads everything else.

```powershell
.\selftest.ps1 -Apk
```

The APK: `app\build\outputs\apk\debug\app-debug.apk`. Directly: `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.

**Signed release:** create a `keystore.properties` file in the root (`.gitignore` excludes it; never commit it):

```properties
storeFile=C:/ut/a/kulcshoz/release.jks
storePassword=...
keyAlias=...
keyPassword=...
```

Then: `./gradlew :app:assembleRelease` → `app/build/outputs/apk/release/app-release.apk`.

Bridge firmware: [esp8266/README.md](esp8266/README.md).

</details>

<details>
<summary>Project layout</summary>

```
app/src/main/java/hu/steintyqsou/grannylauncher/
  core/        pure Kotlin, no Android — covered by the unit tests
  core/alert/  alerts: events, codes, text, settings, MQTT packets
  alert/       sending alerts (SMS, Telegram, MQTT), phone monitors
  data/        persistent settings
  guard/       the guard (accessibility service) and protected mode
  radio/       listening to the 433 MHz bridge over UDP
  sms/         receiving and storing SMS/MMS
  telephony/   calls, contacts, call log, speakerphone
  ui/          Activity, screens, adapters
esp8266/       radio bridge firmware and build guide (Wemos D1 mini)
design/        design source for the interface
```

</details>

<details>
<summary>Roadmap</summary>

- [x] Alerts: several caregivers, per-event switches, compact messages, SMS / Telegram / MQTT
- [x] Switchable guard strips, thin bottom bar; Camera in the tour
- [x] Bridge firmware v2: setup web page, home Wi-Fi, mDNS, factory-state warning, acknowledged codes, physical factory-reset button
- [x] Radio button: open an app, message several recipients over several channels
- [ ] Editor mode: themes, colour schemes, font size, tile size, scrollable tile wall, customising every screen — current look by default
- [ ] Flexible layout for other screen sizes (small phone, tablet, landscape)
- [ ] Export and import of settings
- [ ] Bridge firmware: power-cut and battery monitoring
- [ ] Decoder app for the compact codes
- [ ] Radio button: several tasks per button, and more actions (e.g. smart-home command)
- [ ] One-tap video call (e.g. starting a WhatsApp or Telegram call from a tile)

</details>

## Disclaimer

This app and the radio bridge are developed by a private individual in their spare time, in good faith, but **without any warranty**.

- **It is not a medical device or an emergency service.** It does not replace 112/911, professional care, a monitoring service, or someone checking in on the elderly person regularly. Do not make it the only way to call for help.
- **Anything can fail:** the phone's battery can run out, the network can drop, Android or the manufacturer's power saving can stop background monitoring, an SMS or Telegram message can be delayed or lost, a radio button press may not get through. **Test it regularly** (Help button, test message, radio button), especially after a phone update.
- **You use it at your own risk.** The author is not liable for any damage, injury, missed help, data loss or cost (e.g. SMS charges) arising from using the app or the bridge, or from them not working. The exact legal wording is in sections 15 and 16 of the [GPL-3.0 licence](LICENSE) ("Disclaimer of Warranty", "Limitation of Liability").
- **Consent:** protected mode and alerts supervise another person's phone. Install it only with their knowledge and consent (or by decision of their legal representative).
- **The radio bridge is home-built electronics.** Assembly, power supply and compliance with radio rules (433 MHz ISM band, receive only) are the builder's responsibility. Use only a standard, good-quality USB power supply.
- Telegram, WhatsApp, Android and other names mentioned are trademarks of their owners. This project is not affiliated with or endorsed by them.

## Licence

[GNU General Public License v3.0](LICENSE) (GPL-3.0). Free to use, modify and share. Anyone who shares a modified version must publish its source code in the same way. Third-party components: [THIRD_PARTY.md](THIRD_PARTY.md).
