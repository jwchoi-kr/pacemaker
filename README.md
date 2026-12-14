# Pacemaker

Pacemaker is an Android timer that uses a Bluetooth beacon at home to trigger shower reminders and weekend workout locks. It keeps a monthly history of completed sessions on the phone.

## Build

Use JDK 17 and Android SDK 35. Set ANDROID_HOME to your SDK directory. Generate the offline English voice clips on macOS with Python 3 and the Samantha voice before building.

```sh
cd main-app
python3 generate_voice.py
./gradlew assembleDebug
sh test.sh
```

The debug APK is in `main-app/app/build/outputs/apk/debug/`. Open Settings to grant nearby device, location and notification permissions and enable Bluetooth and the Pacemaker accessibility service. The service checks the foreground app during a lock. Restarting the phone clears the lock.

## Home beacon

The ESP32 firmware and both Android apps use the same example UUID `c7d22a75-0e78-4b3a-94f0-110aa03ab81d` with major and minor set to 1. Use a unique UUID for your own setup. Update the UUID bytes in `firmware/include/beacon_config.h`, the UUID string and filter bytes in both BeaconProtocol.java files, and the probe test fixture together.

From the repository root, run `bash firmware/beacon.sh setup`, then `bash firmware/beacon.sh build` and `bash firmware/beacon.sh ports`. Flash with `bash firmware/beacon.sh upload PORT`. The optional `android/` project is a separate beacon diagnostic app.

## Schedule

All times use Asia/Seoul. Morning arrivals run from 08:30 to 13:00 after at least 20 minutes away. Evening arrivals run from 18:00 to 01:00 after at least four hours away. Each window runs once after 30 seconds of reception. Ten active timer minutes clear the shower lock.

On weekends between 08:00 and 11:00, one minute of unlocked screen time at home starts a 20-minute delay. The workout lock clears after three minutes without a beacon signal.
