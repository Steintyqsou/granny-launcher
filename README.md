# Granny Launcher

**English** · [Magyar](README.hu.md)

A simple Android home screen for elderly people. Big buttons, few choices, and no way to leave it by accident. Free, open source, no root needed.

**[⬇ Download](https://github.com/Steintyqsou/granny-launcher/releases/latest)** · Android 7.0 or newer · English and Hungarian

---

## 1. The home screen

<table>
<tr>
<td width="280"><img src="docs/screenshots/en-home.png" width="260" alt="Home screen"></td>
<td>

Only what's needed: **Help**, **Phone**, **Messages**, plus anything else you add (Camera, Gallery, favourite people, an app or two).

A red number on a tile means a missed call or an unread message.

There's no way out. The notification shade can't be pulled down, the system buttons are covered, and if something else opens anyway, the home screen comes back.

</td>
</tr>
</table>

## 2. Help

<table>
<tr>
<td width="280"><img src="docs/screenshots/en-help.png" width="260" alt="Call for help"></td>
<td>

One press, a ten-second countdown, and the phone calls the number you set, on speaker. Caregivers get a message at the same time.

If it was an accident, **Back** cancels it.

</td>
</tr>
</table>

## 3. Phone

<table>
<tr>
<td width="280"><img src="docs/screenshots/en-phone.png" width="260" alt="Phone"></td>
<td>

At first only the **favourites** show, in large letters. Tap a name and the call starts.

- **All contacts**: the full list
- **Call log**: who called, who we called
- **Dial**: a big number pad

A red dot next to a name: that person called and hasn't been called back yet.

</td>
</tr>
</table>

## 4. Messages

<table>
<tr>
<td width="280"><img src="docs/screenshots/en-messages.png" width="260" alt="Messages"></td>
<td>

At first only **unread** messages show.

- **All**: every message
- **Chats**: grouped by person, with the older ones
- **Saved**: messages she saved while reading
- **New message**: a ready-made sentence or her own text, pictures too

</td>
</tr>
</table>

## 5. Caregiver mode

<table>
<tr>
<td width="280"><img src="docs/screenshots/caregiver-clock.webp" width="260" alt="Caregiver mode: hold the clock"><br><br><img src="docs/screenshots/en-caregiver-home.png" width="260" alt="Caregiver mode"></td>
<td>

**Hold the clock for 3 seconds** and enter the PIN. Granny won't bring this up by accident.

Four new buttons appear:
⚙ settings · ✏ edit the home screen · 🔒 lock again · 🏠 switch to the phone's own home screen

When the screen turns off, caregiver mode ends by itself.

</td>
</tr>
</table>

### What you can set up as a caregiver

- 📞 **Calls:** automatic answering for the people you choose, automatic speakerphone, a delay against accidental calls.
- 🖐 **Handling:** cover strips, Back bar, large keyboard, long press for shaky hands, accidental-touch protection.
- 📻 **Radio buttons:** a button on a cheap 433 MHz remote can be
  - a **speed-dial button** (calls someone),
  - a **message button** (SMS or Telegram to several people at once),
  - a **function button** (SOS, answer or hang up, open an app).

  Works even when the phone is in another room. It needs a small Wi-Fi bridge you can build yourself: [build guide](esp8266/README.md) (Hungarian).
- 🔔 **Alerts** (below).

## 6. Alerts for the family

<table>
<tr>
<td width="280"><img src="docs/screenshots/en-alerts.png" width="260" alt="Alerts"></td>
<td>

Caregivers get an SMS or a Telegram message when something happens:

- 🔋 **battery and charging**
- 🆘 **a call for help**
- 📻 **radio bridge status**
- 📶 **phone and network**: restart, shutdown, Wi-Fi, aeroplane mode
- 🛡 **protection**: guard turned off, wrong PIN. So you'll know if Granny is trying to get out.

Every event can be turned on or off. Alerts can also go to a smart-home system (MQTT).

</td>
</tr>
</table>

---

## Installing

1. Download the APK from the [releases](https://github.com/Steintyqsou/granny-launcher/releases/latest) and install it.
2. Open it. The setup walks you through everything and ends with a short tour.

On Android 13 and later the guard sometimes can't be turned on ("Restricted setting"). In that case: Settings → Apps → Granny Launcher → ⋮ → Allow restricted settings.

**Tip:** no app can disable the power button. A case that covers it helps a lot. It's also worth keeping the phone on a charging stand.

## Disclaimer

Simplicity and reliability were the main goals during development, but the app may still contain bugs. We therefore can't accept liability for any damage resulting from its use.

The remote's buttons talk to the phone through a Wi-Fi bridge. If the bridge, the Wi-Fi or the phone isn't working, pressing a button won't start an emergency call either. So it's worth keeping a dedicated, commercially made emergency alarm next to the buttons as well.

This app is not a medical device and does not replace the emergency number.

## For developers

Kotlin, JDK 17, Android SDK 34. Build and tests: `.\selftest.ps1 -Apk`. Bridge firmware and wiring: [`esp8266`](esp8266/README.md). Alert codes: [`AlertEvent.kt`](app/src/main/java/hu/steintyqsou/grannylauncher/core/alert/AlertEvent.kt).

## License

[GPL-3.0](LICENSE). Free to use and share, but anyone who shares a modified version must publish its source too. Third-party parts: [THIRD_PARTY.md](THIRD_PARTY.md).
