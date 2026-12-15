# Chanakaya 10.7 Scam Shield pilot

This is an opt-in, local pilot for Android, with no paid API. Install over the matching 10.6 Vosk Pilot or as a separate app from Preview. The GitHub checkout requires the model preparation step. The source ZIP includes the model.

```sh
python3 prepare_vosk.py
./gradlew :app:testPilotDebugUnitTest :app:assemblePilotDebug
```

## Setup

Open Guardian → Scam Shield • calls and SMS. Allow notifications and install an offline English Android TTS voice. Voice warnings use the current device volume and audio routing. They can be muted, delayed or audible to other people. Choose mute to keep notification alerts.

- **Incoming calls** require Android 10+ and the caller ID and spam role. This replaces any existing role holder. Choose Chanakya, return and enable call warnings. Grant display over other apps for a temporary Reject button. The call is allowed if ignored, Android suppresses the overlay, or screening cannot finish. No permanent hang-up control is installed. The 3.6-second response timer starts in onScreenCall. Android allows about five seconds for the overall screening decision. The phone may begin ringing only after the decision. Late taps cannot end a call.
- **Local list** starts empty. Use Add or remove to manage Indian 10-digit numbers, optionally with +91. SQLite stores exact keyed HMAC fingerprints with an Android Keystore key. Unknown 140 numbers are checked separately. A prefix is a risk signal, not proof of fraud. Contact matches are excluded. Without contacts permission the system normally only supplies non-contacts. Hidden, foreign and unsupported numbers fail open. No database is downloaded.
- **Incoming SMS** requires RECEIVE_SMS and the separate SMS switch. Android or an installer can restrict this permission. This check does not need inbox access. Multipart messages are joined before classification. New messages from Indian private mobile numbers containing the supported lure words or short links trigger suspected-fake alerts. No SMS is deleted, suppressed or uploaded by the shield. Headers, other countries and unsupported links can evade detection. The Play build excludes the SMS receiver and all three pilot services for scam checks.
- **Live check** is experimental. Stop Talk, Vosk and Gemini Live first. During a speakerphone call, with all participants consenting, open Guardian and start the live check. Allow microphone and notifications. After granting permissions tap Start again. Standard Android apps cannot rely on access to active call audio. The service only samples microphone input made available by Android and never requests the telephony audio stream. Audio and transcripts are processed in memory. Silence for ten seconds ends the check with an unavailable notice. Non-silent input does not prove that the caller is audible. The first detected risk phrase, speaker off, timeout or Stop ends this session. The assistant does not restart itself after this session.
- No alert is evidence of safety. Verify suspicious requests independently. A single word such as police can have legitimate uses. Alerts use cautious language. Link-free SMS receives a general warning.

## Verification and limitations

The pilot was built using Kotlin, Android API 36, AAPT2, D8 and a test signing key. JVM tests cover normalization, contacts and list decisions, sender restrictions, URL boundaries, keywords and existing command parsing. Synthetic English desktop Vosk tests are smoke checks only. Standalone initialisms and short words can be missed. No live call, SMS, overlay timing, device audio route, role assignment or speakerphone test has been performed. Test with consenting participants on target devices before relying on this pilot.

References

- https://developer.android.com/reference/android/telecom/CallScreeningService
- https://developer.android.com/media/platform/sharing-audio-input
- https://developer.android.com/reference/android/provider/Telephony.Sms.Intents
