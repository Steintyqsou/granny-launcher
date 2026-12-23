# Granny Launcher (Nagyi Launcher)

**English** · [Magyar](README.hu.md)

A simple Android home screen for elderly people. Big buttons, few choices, and no way to leave it by accident. Free, open source, and no root needed.

**[Download](https://github.com/Steintyqsou/granny-launcher/releases/latest)** · Android 7.0 or newer · English and Hungarian

<table>
<tr>
<td align="center"><img src="docs/screenshots/en-home.png" width="230" alt="Home screen"><br>Home screen</td>
<td align="center"><img src="docs/screenshots/en-help.png" width="230" alt="Call for help with countdown"><br>Call for help</td>
<td align="center"><img src="docs/screenshots/en-incoming-call.png" width="230" alt="Incoming call"><br>Incoming call</td>
</tr>
<tr>
<td align="center"><img src="docs/screenshots/en-phone.png" width="230" alt="Contacts"><br>Phone</td>
<td align="center"><img src="docs/screenshots/en-messages.png" width="230" alt="Messages"><br>Messages</td>
<td align="center"><img src="docs/screenshots/en-caregiver-home.png" width="230" alt="Home screen in caregiver mode"><br>Caregiver mode</td>
</tr>
</table>

## A quick tour

This is roughly what the built-in tour shows at the end of the first setup.

**Home screen.** Only what the caregiver put there: Help, Phone, Messages, and if needed Camera, Gallery, Flashlight, a few favourite people or apps.

**Help.** Pressing it starts a ten-second countdown, then the phone calls the number you set, on speaker. If it was an accident, Back cancels it.

**Phone.** Favourites, all contacts, call log and a dial pad. A red dot next to a name means that person called and hasn't been called back yet.

**Messages.** New messages in large text. Replies can be picked from ready-made sentences, and pictures can be sent too.

**Back.** The red bar at the bottom takes you to the home screen from anywhere.

**Caregiver mode.** Hold the clock for 3 seconds (or both volume buttons together) and the phone asks for a PIN. Four new icons appear: a gear for settings, a pencil to edit the home screen, a padlock to lock it again, and a house to switch to the phone's own home screen. When the screen turns off, caregiver mode ends by itself.

Granny can't bring this up by accident, and without the PIN she can't get any further.

## What makes it different

- **It really locks the phone, without root.** The notification shade can't be pulled down, the system buttons are covered, and if another app somehow opens, the home screen comes back. This works through the phone's accessibility service, which only sees which app is in front. It doesn't read what's on screen or what's typed.
- **Its own call and message screens.** They look the same on every phone, with huge Answer and Decline buttons. Calls from people you choose are answered automatically, on speaker.
- **Radio panic button.** A cheap 433 MHz remote (pendant, key fob, wall switch) can start a call, an SOS or a message even when the phone is in another room. It needs a small Wi-Fi bridge you can build yourself for a few dollars. [Build guide](esp8266/README.md) (Hungarian)
- **It tells the family.** When the battery runs low, someone asks for help, the phone is switched off or the bridge goes quiet, caregivers get an SMS or a Telegram message. It can also report to a smart-home system (MQTT).
- **No server, no account, no ads.** Everything stays on the phone, and messages only go where the caregiver set them to.

## Tips

- No app can disable the power button. A case that covers it helps a lot.
- Keep the phone on a charger, for example a desk stand. Below 15% a red "Charge me!" shows in the top bar.
- The Help button only calls the number you set. It does not call 112/911 on its own.

## Installing

1. Download `granny-launcher-<version>.apk` from the [releases](https://github.com/Steintyqsou/granny-launcher/releases/latest) and install it on the phone.
2. Open it. The setup walks you through everything step by step: PIN, permissions, home screen, phone and SMS app, guard, battery, SOS number.
3. The tour comes last. After that the phone is ready to hand over.

On Android 13 and later the guard sometimes can't be turned on ("Restricted setting"). In that case: Settings → Apps → Granny Launcher → ⋮ in the top right → Allow restricted settings.

## Disclaimer

Simplicity and reliability were the main goals during development, but the app may still contain bugs. We therefore can't accept liability for any damage resulting from its use.

The remote's buttons talk to the phone through a Wi-Fi bridge. If the bridge, the Wi-Fi or the phone isn't working, pressing a button won't start an emergency call either. So it's worth keeping a dedicated, commercially made emergency alarm next to the buttons as well.

This app is not a medical device and does not replace the emergency number.

## For developers

Written in Kotlin; you need JDK 17 and Android SDK 34. Build and tests: `.\selftest.ps1 -Apk`. The bridge firmware and wiring are in [`esp8266`](esp8266/README.md), the alert codes in [`AlertEvent.kt`](app/src/main/java/hu/steintyqsou/grannylauncher/core/alert/AlertEvent.kt).

## License

[GPL-3.0](LICENSE). Free to use and share, but anyone who shares a modified version must publish its source too. Third-party parts: [THIRD_PARTY.md](THIRD_PARTY.md).
