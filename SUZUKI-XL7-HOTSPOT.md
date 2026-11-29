# Wireless Android Auto on the Suzuki XL7 (hotspot mode)

This project is AA-Bridge 1.3.0 (github.com/alimorgaan/AA-Bridge, GPL-3.0) with one addition:
a **phone-hotspot** wireless mode for head units that can join a Wi-Fi network but
don't show up as a Wi-Fi Direct device.

## Why the original wireless mode can't see the XL7

AA-Bridge only looks for the car as a Wi-Fi Direct peer, and only accepts the car's
connection on a Wi-Fi Direct (`p2p*`) interface. A head unit that joins a hotspot
instead never appears in that list, and its connection would be refused.

## What hotspot mode does

1. You join the car to the phone's hotspot (the car's own Wi-Fi settings).
2. The app finds the car on the hotspot network in two ways at once:
   - the car's `_EasyConn._tcp` mDNS record, and
   - a sweep of the hotspot subnet for the CarbitLink hello port, 10930.
3. It sends the same CarbitLink "hello" as Wi-Fi Direct mode. The car connects back to the
   phone on ports 10920–10922, and those connections are now accepted on the hotspot interface.
4. Android Auto runs exactly as over cable.

Code: `wireless/HotspotLink.kt` (new), `wireless/CarFinder.kt` (new),
`link/SocketTransport.kt` (accepts hotspot interfaces while hotspot mode is on),
`service/UsbLinkForegroundService.kt` (picks hotspot vs Wi-Fi Direct),
`ui/NearbyCarsScreen.kt` (the "Car on my phone's hotspot" choice).

## Install

If the original AA-Bridge from GitHub is installed, uninstall it first: this build has
the same app ID but a different signature.

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

Do the normal one-time setup the app walks you through (Android Auto developer mode,
Start head unit server). Cable should keep working as before; check that first.

## Test in the car

1. Phone: turn on **Mobile hotspot**.
2. Car: Settings → Wi-Fi → join the phone's hotspot. Wait until it shows connected.
3. Car: open **EasyConnection**. If it has a wireless / Wi-Fi / "Android WiFi" option, choose it
   and stay on that page.
4. Phone: open the app → **Connect without a cable** → tap **Car on my phone's hotspot**.
5. Wait up to 2 minutes. It searches every few seconds.

Once it streams once, the choice is remembered: opening the app later reconnects by itself
(hotspot on, car joined).

## If it doesn't connect, send the wireless log

Developer tools → export logs (the `wireless` log). The lines starting with `hotspot:` tell us
which case we're in:

| Log line | Meaning |
|---|---|
| `no hotspot interface yet` | The phone's hotspot isn't on, or the phone names it oddly. Send the line anyway. |
| `interfaces swlan0=192.168.x.1/24` (or similar) | The hotspot was found; the sweep is running. |
| `devices without port 10930: 192.168.x.y open=[...]` | The car joined but isn't listening on the hello port. The `open=` list shows what it does listen on; that's the next thing to work from. |
| `car at 192.168.x.y (via ...)` then `hello answered` | The car was found and replied; anything after this is the normal session. |
| `hello as carbitlink: no connect-back` | Found the car but it didn't connect back. Try with EasyConnection's wireless page open on the car. |
| `refused tcp:10922 from ... on <iface>` | The car tried to connect on an interface we didn't expect; send the interface name. |

A head-unit logcat while doing this (if the car allows adb) would help even more.

## Findings from the first car test (2026-11-29)

- Hotspot mode works on the XL7: the car (10.58.9.25 on the phone's `wlan1` hotspot) answered
  the hello and streamed Android Auto for about 70 s until it was stopped.
- After that session, the car's `_EasyConn._tcp` record moved from port **10930** to **10931**.
  Port 10930 still accepted connections but never answered, so every later hello failed.
- Fix: the hello now goes to the mDNS port first, then to every open port in 10930–10939
  (highest first). After a session ends the car is looked up again, not re-helloed on the old port,
  and a failed hello keeps retrying for up to 2 minutes.

## Known gaps

- Not yet tested in an XL7: everything above comes from code reading, not a drive.
- Some head units expect the **phone** to announce itself over mDNS, or use a QR code instead.
  If the log shows the car on the hotspot but no open ports, that's the likely next step.
- One existing unit test (`CarSessionServerCheckTest`) fails on macOS in the original project
  too; it's about how macOS binds ports, not about this change.
