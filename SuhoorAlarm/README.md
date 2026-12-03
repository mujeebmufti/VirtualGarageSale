# Suhoor Alarm (Android)

Wakes you a fixed amount of time before suhoor ends, every day of Ramadan. Because Fajr shifts
a minute or two each day, the alarm is recomputed after each ring, so you always get exactly
your prep time (e.g. 40 min) without touching it.

## Features
- Uses your location (coarse, works offline after that); "Use my current location" to update when travelling.
- Suhoor ends at **Fajr** or **Imsak** (Imsak = Fajr − N minutes, default 10, adjustable).
- Fajr method: MWL, ISNA, Egypt, Umm al-Qura, Karachi, Tehran, Gulf.
- Prep time you choose; alarm = suhoor end − prep time.
- Ramadan auto-detected (Umm al-Qura calendar), with a ±2 day adjustment for local moon sighting.
  Turn "Only during Ramadan" off to ring every day (e.g. for other fasts).
- Full-screen alarm over the lock screen on the alarm volume, with snooze; re-armed after reboot,
  time-zone or clock changes. Shows the next 7 days' alarm times.

## Build
Open this `SuhoorAlarm` folder in Android Studio and press Run, or:

    ./gradlew assembleDebug     # APK: app/build/outputs/apk/debug/app-debug.apk

Requires the Android SDK (API 35). No third-party libraries.

On first launch allow location and notifications. On Android 14+, if a red note says full-screen
alarms are off, tap it and allow them.
