# T-Embed Remote

Android app for the **T-Embed CC1101 WiFi repeater** firmware
([hackitwithseo/tembed-thing](https://github.com/hackitwithseo/tembed-thing)).
Join the repeater's Wi-Fi, open the app and control it from your phone — no web
browser, no typing IP addresses.

<p align="center">
  <img alt="Kotlin" src="https://img.shields.io/badge/Kotlin-1.9-7F52FF">
  <img alt="Compose" src="https://img.shields.io/badge/Jetpack%20Compose-Material%203-35E6F2">
  <img alt="minSdk" src="https://img.shields.io/badge/minSdk-26-3DDC97">
</p>

## What it does

- **Auto-discovery that survives IP changes** — the app broadcasts a UDP
  `TEMBED?` beacon (port 32227) that the firmware answers with its current
  hotspot address, then falls back to the Wi-Fi gateway, the factory default
  `192.168.4.1` and the last address that worked. If the device moves while the
  app is open, the next refresh re-discovers it and follows the new IP. Works
  after a factory reset and after the hotspot subnet was rotated.
- **Live dashboard** — clients, hotspot and upstream IP, signal strength, MAC
  identity, battery, uptime and the number of IP changes, refreshed every 2.5 s.
- **Change IP** — one button with a confirmation dialog. The device takes a new
  MAC address, DHCP hostname and lease.
- **Controls** — radio on/off, hidden Wi-Fi, auto change IP, move-hotspot-subnet,
  and the mobile-control switch itself.
- **Network editor** — hotspot/repeater mode, hotspot name and password, channel,
  subnet, upstream network and password, MAC identity (factory / random / cloned).
- **Mobile control gate** — the firmware only accepts changes while "Mobile ctl"
  is on. The app shows a dedicated screen with a switch when it is off.
- **Wi-Fi binding** — requests are bound to the Wi-Fi link, so the app still
  reaches the device when mobile data is the default route.

Deliberately **not** in the app: factory reset, screen brightness and the RGB
LED. Those stay on the device.

## Install

Grab `tembed-remote.apk` from the latest release or the **Actions** artifact, copy
it to the phone and open it (allow installing unknown apps for your file
manager/browser when asked). The APK is debug-signed, which is fine for
sideloading.

Requirements: Android 8.0 (API 26) or newer.

## Use

1. Flash firmware **2.3 or newer** from
   [tembed-thing](https://github.com/hackitwithseo/tembed-thing). Older builds do
   not have the `/api/*` endpoints.
2. On the phone, join the repeater's hotspot (default `T-Embed-Net` /
   `wifishare`).
3. Open **T-Embed Remote**. It scans and connects automatically.
4. If it cannot find the device, tap **Open Wi-Fi settings**, join the hotspot and
   scan again — or type the address by hand.

After a factory reset the device comes back as `T-Embed-Net` / `wifishare` at
`192.168.4.1`; the app's scan already tries that address, so just reconnect the
phone to the new hotspot.

## Build

```bash
gradle assembleDebug
# app/build/outputs/apk/debug/app-debug.apk
```

Needs JDK 17, Android SDK 34 and Gradle 8.7+. CI does this on every push and
uploads `tembed-remote-apk`.

## Firmware API used

The app talks to the firmware over plain HTTP on port 80.

| Route | Method | Purpose |
| --- | --- | --- |
| `/api/state` | GET | JSON snapshot; also answers while mobile control is off |
| `/api/set` | POST | Apply form-encoded fields (partial updates allowed) |
| `/api/ip` | POST | Change the upstream MAC/hostname and renew the lease |
| `/api/mobile` | POST | Turn mobile control on or off (`on=1` / `on=0`) |

Fields accepted by `/api/set`:

| Field | Values |
| --- | --- |
| `radio` | `0` / `1` |
| `hidden` | `0` / `1` |
| `mode` | `0` hotspot, `1` repeater |
| `assid` | hotspot name, 1–32 chars |
| `apass` | hotspot password, 8–63 chars |
| `chan` | 1–13 |
| `lan` | 2–254 (third octet of `192.168.<lan>.1`) |
| `ussid` | upstream name, 0–32 chars |
| `upass` | upstream password, 0–63 chars |
| `macmode` | `0` factory, `1` random, `2` cloned |
| `macclone` | `AA:BB:CC:DD:EE:FF` |
| `autorot` | `0` / `1` |
| `rotlan` | `0` / `1` |
| `mobile` | `0` / `1` |

While mobile control is off, everything except `/api/state` and `/api/mobile`
answers `403` with a JSON error.

## Security

The API has no login: anyone connected to the hotspot who knows the route can
change settings, exactly like the built-in web panel. Treat the hotspot password
as the access control, and turn mobile control off when you do not want the
device to accept those requests.

Cleartext HTTP is allowed only because the device serves plain HTTP on the local
hotspot; no traffic leaves the network.

## Layout

```
app/src/main/java/com/tembed/remote/
  MainActivity.kt       Compose entry point
  DeviceClient.kt       HTTP, discovery, JSON parsing
  RemoteController.kt   state holder and actions
  ui/Theme.kt           dark neon palette
  ui/Screens.kt         connect, dashboard, controls, network editor
```
