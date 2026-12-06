# HeadLink

HeadLink brings Android Auto to cars whose screen only supports CarbitLink (EasyConnection) or QDLink phone mirroring.
It runs on the phone, starts a local Android Auto session and sends it to the car over a USB cable or wirelessly.

Tested on a 2024 Suzuki XL7 (EasyConnection head unit), over cable and over the phone's Wi-Fi hotspot.
See [SUZUKI-XL7-HOTSPOT.md](SUZUKI-XL7-HOTSPOT.md) for how hotspot mode works and how to test it.

## Connecting

Pick the method once on Home → Connect with … → Change; HeadLink remembers it.

- **Phone hotspot (recommended):** turn on the phone's hotspot, join it from the car's Wi-Fi settings, open EasyConnection
  on the car, then tap Connect.
- **Wi-Fi Direct:** for head units that show up in the Nearby cars list.
- **Same Wi-Fi network:** phone and car both on one network (the car's own hotspot, a pocket router). Found the same way
  as hotspot mode, on the phone's normal Wi-Fi. Not yet tested in a car.
- **USB cable:** plug the phone into the car's USB port, choose HeadLink and Always.

Settings → Connect automatically: pick the car's Bluetooth from your paired devices. When it connects, HeadLink starts
looking for the car. If Android blocks that from the background, a "Your car is on" notification connects in one tap.
Prefer wireless: opening HeadLink reconnects to a car it reached wirelessly before.

Phone screen on the car: while connected, tap Show phone screen on the car (on the phone, or on the car's Closed screen)
and allow Android's screen-capture prompt. The car shows the whole phone screen, for apps Android Auto doesn't have;
tap Android Auto on the car to go back. The buttons on the car's left edge hide after a few seconds (tap the › tab to
bring them back); with the phone sideways, Fill covers the whole car screen by cropping the sides. You control it
from the phone: taps on the car screen don't reach the phone yet (that used an accessibility service, which Play Protect
blocks on sideloaded apps; a Shizuku-based version is planned). Use it only when parked.
Ported from CarAALink's mirroring, which AA Bridge had removed.

Languages: English and Bahasa Indonesia. HeadLink follows the phone's language, or pick one in Settings → Language
(on Android 13+ also in the phone's Settings → Apps → HeadLink → Language). Text lives in `res/values/strings.xml` and
`res/values-in/strings.xml`; a unit test fails if a string is missing from the Indonesian file.

One-time setup: turn on Android Auto developer mode (tap Version 10 times in Android Auto settings), then ⋮ → Start head unit server.

## Building

Needs JDK 17 and the Android SDK.

```bash
./gradlew assembleDebug
```

## Credits and license

HeadLink is a modified version of [AA Bridge](https://github.com/alimorgaan/AA-Bridge) by Ali Morgan,
which is based on [CarAALink](https://github.com/JObersi10/CarAALink) by JObersi10.
Changes in HeadLink: phone-hotspot wireless mode, phone-screen mirroring restored from CarAALink, new name and app ID, no update check, no donation prompts.
Modified by [adyra](https://github.com/adyra), November–December 2026; see the git history for each change and its date.

GPL-3.0, see [LICENSE](LICENSE). The Inter and Space Grotesk fonts are under the SIL Open Font License, see [docs/font-licenses](docs/font-licenses). If you share the app, share its source code under the same license.
The Android Auto head unit certificate comes from aasdk, see [PROVENANCE.md](app/src/main/assets/aa/PROVENANCE.md).

Android Auto is a trademark of Google LLC. HeadLink is not affiliated with Google, Suzuki, or the makers of CarbitLink or QDLink.
