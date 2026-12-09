# Vice Radio

Android Auto radio app for the 23 GTA VI stations, including WKTT and The Wipe. Unofficial and not affiliated with Rockstar Games, Take-Two, or Google.

[Download the APK and read the setup guide](https://dorony.github.io/vice-radio/).

## Use it

1. Install the signed APK on your Android phone. Open Vice Radio and pick a station, or tap **Play** to tune to your last station. On fresh installs, **Play** starts on Flash FM.
2. For sideloaded media apps, open the phone’s **Android Auto settings**, tap **Version** repeatedly to enable developer mode, and turn on **Developer settings → Unknown sources** from the three-dot menu. Reconnect while parked.
3. On the car display, open **Vice Radio → Stations**. Your steering-wheel next/previous buttons should switch stations if the car routes them to Android Auto. The station browser requests a single artwork grid. Android Auto controls the final layout on each head unit.
4. Every station runs on a shared clock, so tuning in or returning after a pause resumes at the current part of the broadcast.

## Audio

The [GTA Music fan player](https://gtamusic.fun/gta-6-radio-stations/) supplies the online feeds. Playback needs an internet connection, and feed availability can change. The APK and repository contain no GTA audio recordings, and the app does not rehost audio. The phone illustration and all 23 station covers are original. Covers ship with the app and are exposed to Android Auto and the Now Playing screen as local Android resources. No account or subscription is required. Vice Radio adds no analytics.

## Development

JDK 17 or 21, Android SDK platform 36 and build-tools 36.0.0. Run:

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

For APK verification: `apksigner verify --verbose --print-certs app/build/outputs/apk/debug/app-debug.apk`. Do not check in signing keys or recordings. Keep the same signing key for in-place updates. An APK signed with another key cannot update an installed copy without first uninstalling it.

See [Android Auto testing](https://developer.android.com/training/cars/testing) and [Desktop Head Unit setup](https://developer.android.com/training/cars/testing/dhu). DHU needs an Android phone or emulator with the actual Android Auto host. Do not count unit tests, manifest checks, or plain Android media key dispatch as physical head-unit validation.
