# DriveCast

DriveCast brings Android Auto to cars whose screen only supports CarbitLink (EasyConnection) or QDLink phone mirroring.
It runs on the phone, starts a local Android Auto session and sends it to the car over a USB cable or wirelessly.

Tested on a 2024 Suzuki XL7 (EasyConnection head unit), over cable and over the phone's Wi-Fi hotspot.
See [SUZUKI-XL7-HOTSPOT.md](SUZUKI-XL7-HOTSPOT.md) for how hotspot mode works and how to test it.

## Connecting

- **Cable:** plug the phone into the car's USB port, choose DriveCast and Always.
- **Wireless (hotspot):** turn on the phone's hotspot, join it from the car's Wi-Fi settings, open EasyConnection on the car,
  then in DriveCast tap Connect without a cable → Car on my phone's hotspot.
- **Wireless (Wi-Fi Direct):** for head units that show up in the Nearby cars list.

One-time setup: turn on Android Auto developer mode (tap Version 10 times in Android Auto settings), then ⋮ → Start head unit server.

## Building

Needs JDK 17 and the Android SDK.

```bash
./gradlew assembleDebug
```

## Credits and license

DriveCast is a modified version of [AA Bridge](https://github.com/alimorgaan/AA-Bridge) by Ali Morgan,
which is based on [CarAALink](https://github.com/JObersi10/CarAALink) by JObersi10.
Changes in DriveCast: phone-hotspot wireless mode, new name and app ID, no update check, no donation prompts.

GPL-3.0, see [LICENSE](LICENSE). If you share the app, share its source code under the same license.
The Android Auto head unit certificate comes from aasdk, see [PROVENANCE.md](app/src/main/assets/aa/PROVENANCE.md).

Android Auto is a trademark of Google LLC. DriveCast is not affiliated with Google, Suzuki, or the makers of CarbitLink or QDLink.
