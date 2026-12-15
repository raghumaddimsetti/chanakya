# Chanakaya 10.6 pilot

The source ZIP includes the offline Indian English Vosk model. For a GitHub checkout, run the first command below to download and checksum the original model before building. Use Android SDK 36 and JDK 17 or 21.

```sh
python3 prepare_vosk.py
./gradlew :app:testPilotDebugUnitTest :app:assemblePilotDebug
```

The microphone and wake lock declarations are in the main manifest. Pilot adds both Chanakaya services, the display permission, Vosk, JNA and the WhatsApp-only XML. The Play flavor omits these additions. The original accessibility shortcut opens the app and is independent of WhatsApp control. The pilot APK is test-signed with a separate application ID from 10.5 Preview. Do not use it as a Play release.

## Setup

1. Install English (India) speech and TTS voices, plus Telugu recognition where available. Select English or Telugu in Chanakya. Use Normal mode with audible media volume.
2. For calling, grant Contacts and Phone and opt into Profile → Voice calls. For WhatsApp, grant Contacts. Go to Hands-free → Vosk → WhatsApp access and review Chanakaya WhatsApp control before enabling it. It can inspect WhatsApp UI and send a message. Leave it disabled if not needed. Do not bypass device restrictions. Neither SMS nor Phone State access is needed.
3. Hands-free → Vosk → Start listening. Allow microphone and notifications. Keep the microphone notification visible. Say Chanakaya, wait for Yes, cheppandi and speak one command. Wake detection uses a phonetic grammar, not speaker verification. Anyone nearby can issue commands and answer prompts. Use only in a private environment.
4. Stop using the foreground notification, the Hands-free menu or the command Stop listening. Low battery, microphone revocation, model failure, force-stop, process termination or restart can end the session. Restart from the visible app.

## Commands and limits

- Call Dad or నాన్న కి కాల్ చేయి. Verify the contact and last four digits. Say yes or అవును within 15 seconds. No attempts to hang up or bypass a phone lock. Other audio modes such as a phone call suspend wake capture.
- WhatsApp Dad message I am on my way. After checking the readback, say yes send or అవును పంపు. Any other response cancels. A phone-number deep link opens the contact after exact local lookup. National numbers use India. Use international numbers for other regions. A new WhatsApp Conversation window, matching title, editable empty composer, unchanged text and visible send control must be present. No draft overwrite or send retry. UI changes may prevent sending. Verify delivery in WhatsApp.
- Play classical music on YouTube tries a media intent, then search. YouTube cricket opens results. Chrome weather in Hyderabad searches Google. Playback and background launches depend on Android and the destination app.
- The offline wake stage releases AudioRecord before TTS and Android recognition. Commands use local recognition where available. Other Android recognizers can send audio to their provider. Language switching depends on supported API 34+ recognition services. Tenglish is best effort.
- Screen wake is time limited. Android can deny the display request. Unlock before the command. Screen-off idle and battery drain require hardware checks. This mode only handles the commands listed above. Use the original voice mode for general questions.

## QA

Compiled the pilot Kotlin sources against API 36, linked resources with AAPT2, packaged with D8 and verified APK signatures. Gradle plugin resolution failed on the build host. Three JVM test methods passed. Synthetic desktop Vosk checks detected English Chanakaya and Chanakya and Telugu చాణక్య. Telugu చాణకయ was missed. Eight unrelated synthetic phrases were rejected. This small sample is not a real device benchmark.

Before a release, test repeated wake cycles with the screen off, calls with duplicate names, cancellation, locked responses, notification Stop, unsupported language packs, and WhatsApp drafts using a consenting test recipient. No real calls or messages were made during development.
