# Chanakya Astra X 0.8 • Android prototype

Home → Study starts offline five-question aptitude rounds with explanations. Missed IDs persist in the encrypted vault until answered correctly. The active round resets on activity recreation. Home → Expenses requires device credentials. Record today’s INR expenses locally, view totals by month and category, or tap an entry to confirm deletion. Limit 2,000 entries. No bank connection or voice expense logging.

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
