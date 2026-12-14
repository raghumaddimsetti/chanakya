# Chanakya Astra X 0.9 • Android prototype

## 0.9 • Android actions and optional integrations

Use Home → Actions to type a command, or tap the orb and speak with the app visible. Voice recognition depends on the installed language model. These examples cover the supported syntax. Most actions currently use English.

| Try | Result after review |
| --- | --- |
| alarm 6:30 am | Open Clock for the next occurrence. Set a particular day in Clock. |
| timer 10 minutes | Request an Android timer |
| call followed by a number | Open the dialer. You place the call. No contact search. |
| whatsapp Hello Amma | Pick a recipient and send the draft yourself in WhatsApp |
| open maps | Launch Maps. Other supported names are YouTube, WhatsApp, Chrome and Gmail. |
| today ₹450 groceries ki spend chesa | Unlock and confirm a Food entry for today |
| light on / light off | Request a change to one configured Home Assistant light through the private server |

The app does not run these actions from the background. Unrecognized voice questions may be sent to Gemini when configured. Avoid speaking secrets. Do not rely on a voice command for emergency response.

- Guardian → Check text evaluates pasted text locally with keyword rules. It cannot verify URLs or senders. No inbox access.
- Chanakya Niti uses Gemini for practical conflict guidance. Settings → Manage personal AI memories lets you add or forget up to 12 encrypted entries. Entries accompany Gemini requests, including image questions. Forgetting clears local chat context and does not retract earlier submissions. Optional Home suggestions use time of day, remaining focus time and revision count.
- Vision → Live preview uses the rear camera. Start sends up to three still frames for analysis with a minimum five-second gap after each answer. Stop prevents future captures. This is sampled analysis, not video streaming.
- Offline AI requires importing a compatible trusted MediaPipe .task model in Settings. No weights are bundled. Use Home → Ask offline for one text prompt at a time. Model loading can take time and may fail on low-memory devices. No cloud fallback in this path.
- Optional wake word requires a Picovoice account, access key and compatible Android Porcupine 3 custom Chanakya .ppn model. Import from Settings, then start standby and wait for acknowledgement before speaking a command. Standard recognition still handles a wake word plus command in one utterance. Test lock-screen behavior and battery consumption on each target phone.
- Private server mode supports cloud speech for AI replies only. Standard device speech handles local responses and fallback. Network voice is opt-in and may incur charges. See [server setup](server/README.md).

### Verification scope

Standalone Kotlin tests cover actions, simple risk indicators, routing, local commands, practice questions and expense arithmetic. The relay tests mock all upstream calls. Test camera consent and stop, cancellation of each action, locked phone behavior, AI provider changes, model import, network failures and hardware compatibility before release. No APK or running service is included.

Home → Study starts offline five-question aptitude rounds with explanations. Missed IDs persist in the encrypted vault until answered correctly. The active round resets on activity recreation. Home → Expenses requires device credentials. Record today’s INR expenses locally, view totals by month and category, or tap an entry to confirm deletion. Limit 2,000 entries. No bank connection.

Open the AstraX6 directory in Android Studio. Use SDK 35, JDK 17 and Gradle 8.9. No wrapper or APK is bundled.

- Home has a live voice orb. Tap to start a conversation directly. Tap again to stop the microphone. Settings also offers wake-word standby. Both require Android 12+ with an available on-device speech recognizer.
- Today includes a silent 25-minute countdown that stores its end time locally. Add tasks here or by voice. Confirm your device credential to review tasks and notes. Completing a task removes it after confirmation.
- Settings saves the assistant language and address style. The UI is partially localized. Connect a personal Gemini key for this session to use Vision or Sarkari Mitra. AI requests share recent conversation context. Guardian opens safety information and a dialer shortcut.
- Screenshot protection is enabled in the app. Test with sample data.

## Device checks before release

Try microphone denial and retry, standby and direct talk, notification stop, switching languages, and missing on-device recognition. Check focus countdown after rotation and process restart. Test credential cancellation, duplicate tasks, changed lists and deletion confirmation. Check large fonts, TalkBack, camera cancellation and offline AI failures.

Kotlin compilation against Android 15 framework classes and the 26 existing JVM assertions were checked. Android packaging and physical-device behavior remain unverified.

## Historical release notes

# Chanakya Astra X 0.2 — experimental native source
Open in Android Studio with SDK 35, JDK 17 and compatible Gradle. No wrapper or APK included. Grant microphone and notification permissions, enter your own Gemini key and model ID, choose language and relationship, enable standby while activity is visible. Say Chanakya, wait for greeting, then speak. Say goodbye to return to standby. English local commands: add task ..., list tasks, what time is it. Stop microphone via app or notification. AI key and last six conversation turns are held in process memory; after activation text is sent to Google when connected. Tasks are unencrypted local preferences; use sample data only. Clear conversation and tasks separately. Model availability and billing depend on account. This uses text Gemini REST plus Android TTS, not Gemini Live. Repeated on-device speech recognition is experimental, not dedicated low-power wake word; screen-off behavior and battery unverified. Android 12+ with installed on-device recognizer required. No compilation or device tests performed. Pending: dedicated wake word, neural duplex voice, encrypted long-term memory, vision, screen sharing, scam analysis, education, finance, government and farmer data, creator, smart home, reminders, offline model, multi-agent and production backend. No fake implementations of these features.

## v0.3 reliability patch
Wake word plus command parsing, exact wake word boundaries, explicit microphone stop and punctuation normalization. JVM command tests: 10 assertions passed. Run with `kotlinc app/src/main/java/ai/chanakya/astra/Commands.kt tests/CommandsTest.kt -include-runtime -d tests.jar && java -jar tests.jar`.
Android build, device tests, dedicated keyword engine, neural streaming, encryption and remaining product features are release blockers. This is not production ready.

## v4 experimental upgrade
New tasks and explicit remember notes use Android Keystore AES-GCM storage. Existing v3 plaintext tasks are not migrated; delete saved tasks to remove legacy data. Notes are local and are not automatically sent to AI. English/Telugu/Hindi offline command aliases, date and safety dialer added. API key remains session-only. Android integration, encryption on hardware, and screen-off operation are untested. No dedicated wake model, neural audio, camera AI or APK is included. Run the two standalone Kotlin tests separately. Do not release without Android build and device testing.

## V5 changes
User-selected photos and screenshots can be analyzed via Gemini with explicit upload consent. Device credential confirmation gates the private memory display; voice readout is blocked. This is not a full biometric app lock. No image is retained in AI history. Dedicated wake-word model, Gemini Live, smart home, multi-agent and offline generative models remain unimplemented. Android build and device tests unavailable. Existing command tests do not cover these new Android integrations.

## V6 additions
Specialist prompt routing (not independent agents), explicit encrypted AI preference sent to Gemini, camera thumbnail capture with consent, and external Google Home dashboard link (not device control). Six JVM assertions cover routing and preference length. Android compilation and device tests remain unverified. Dedicated wake word, Gemini Live audio, automatic memory, continuous camera/screen capture, biometric app lock, independent agents and offline generative model remain unimplemented. No APK included.
