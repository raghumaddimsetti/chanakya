# Chanakaya 10.8 • internal SOS and utilities pilot

This build can send real SMS, make a real call and disclose a location. It is not a verified emergency service. Do not rely on it as your only way to get help. Keep automatic SOS off until your contacts have agreed and you have tested on your device. A recording or someone nearby can trigger it. False positives, missed speech and delayed or failed alerts remain possible.

## Set up

1. Install over the matching 10.7 Pilot. On Home tap Emergency contacts. Grant Phone and SMS if permitted by the installer, location if wanted, and Camera for torch. Keep notifications and their Cancel action visible. Install a working TTS voice. Location requires enabled phone location and Google Play services.
2. Unlock to edit. The existing trusted number is offered for review on first use. Enter one to three personal numbers. Indian mobiles default to +91. Use international format elsewhere. First is the call target. Saving contacts alone keeps SOS off. Explicitly review and enable automatic SOS, then start Voice service from Home while visible. Reopen setup to disable. Changing the list stops this voice service.
3. During Vosk standby, say Emergency or Chanakaya help. With SOS armed, a recognized phrase starts a 10-second countdown, including while locked. Tap Cancel SOS in notifications. After the spoken warning, you can also try saying cancel or stop. Voice cancellation is best effort. Stopping the voice service before dispatch cancels the countdown. A 60-second cooldown follows dispatch. A disabled SOS notification channel prevents arming a countdown.
4. The app requests a fresh high-accuracy fused fix only during the countdown. It may be approximate. Without a fix it sends a location-unavailable message. It requests an SMS to each approved number via the default SIM and a Telecom speakerphone call to the primary. SIM selection, carrier restrictions, SMS permissions, Android call routing, lack of Play services and device policies can prevent or delay these actions. A sent callback is not delivery confirmation. Check status notifications and the security log.
5. Home shows only the Vosk service state. Tap today's counts for the latest 50 events and access to Scam Shield. Counts start when this update is installed. Blocked means a reject response was submitted, not carrier verification. Suspected SMS counts use local rules. The log keeps event types and times, no message bodies, numbers, audio or coordinates. It is cleared on a new day's first entry.

## Utilities

Say Chanakaya, wait for the greeting, then give a command. English Vosk grammar handles offline commands. Online speech uses the existing Android recognition path. The one-shot local recognizer also handles utilities while muted. Startup still requires a working TTS engine.

- Torch on or Torch off requires camera permission and a flash.
- Battery status reads BatteryManager.
- Set alarm opens Clock. Try Set alarm for six thirty pm. The local grammar covers the twelve hours, AM and PM, in quarter-hour steps. The parser also accepts numeric minutes from Android speech. Android may block opening Clock from the background. Verify the alarm in Clock.
- Where is my phone or Find my phone plays the alarm stream for 30 seconds. Home test runs for 8 seconds. Tap Stop sound to end early. Ringer silent and alarm volume are separate. Zero alarm volume, Do Not Disturb restrictions, audio routing or unavailable tones can silence it. No volume or DND settings are overridden.

## Build and QA

From AstraX6 with Android SDK 36 and JDK 17 or 21, use the commands below. The ZIP already contains the model. GitHub requires the preparation script.

```sh
python3 prepare_vosk.py
./gradlew :app:testPilotDebugUnitTest :app:assemblePilotDebug
```

The provided APK was built using Kotlin, Android SDK tools, D8, local AAR dependencies and the existing test key. Gradle dependency resolution did not finish on the build host. The Play flavor intentionally excludes the pilot dashboard and SOS. Review Google Play SMS permissions and foreground service declarations before a production release.

Before deployment use dedicated test contacts and consenting testers. Check timeout cancellation, duplicate commands, accidental triggers, microphone denial, GPS off, stale/approximate location, no SIM, dual SIM, no Play services, screen lock, speaker routing, muted alarms, reboot, process loss and log rollover. No live call, SMS, GPS, or physical phone test was performed. In desktop synthetic Vosk checks ordinary speech could be confused with emergency phrases. Duration, confidence and negative examples reduce this risk but cannot eliminate it. Some finder and short alarm phrases were missed.
