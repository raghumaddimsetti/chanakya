[10.9 voice fixes, usage and test limits](VOICE_FIX_109.md)

[Voice SOS, offline utilities and dashboard • 10.8 pilot](SOS_PILOT.md)

[Scam Shield pilot setup and limitations](SCAM_SHIELD.md) • 10.7

See [Vosk pilot setup and test limits](VOSK_PILOT.md) for version 10.6.

# Chanakya Astra X 10.5 • screen-off wake

Install over the matching 10.4 preview. On Android 12+ with on-device recognition, open Hands-free → Enable screen-off listening. Allow microphone and notifications. Choose a language with installed voice data, use normal audio mode and turn up media volume. Say Chanaka or Chanakya, wait for the spoken response or startup tone, then ask for the time. Repeat after the screen has been off for several minutes. Standard mode also accepts a wake word and command together. Optional training uses three samples and a separate command.

The visible microphone session returns to standby after replies. Android may restore an interrupted standby session. Direct Talk remains temporary. Stop from the notification or say Chanakya stop listening. Start again after reboot, force stop, a confirmed phone call or low battery shutdown. Continuous recognition uses battery and some phones suspend it. Screen-off and locked requests are restricted to time, date and calculations. Check on physical devices before release. Version code 105.

# Chanakya Astra X 10.4 • hands-free actions

Install over the matching 10.3 preview. Use Profile → Voice calls → Enable calls with spoken confirmation. Allow Phone permission and optionally Contacts for exact name lookup. To avoid broad contact access, choose Set Dad, Mom or another nickname, unlock, add Dad and select one phone number. Say Call Dad, wait for the final four digits, then say yes or అవును within 15 seconds. Unrecognized replies cancel. Requires an unlocked phone and audible speech. Other people nearby can answer. Disable the feature in Profile when unsuitable. Calling stops the voice session.

The app skips its own review dialog for time-specific alarms, timers and supported app launches. The Android clock, background restrictions and SIM selection may still require a tap. Shared messages and spending still require review. Direct voice and standby show their microphone explanations once per mode. Play release code 104. See PLAY_RELEASE.md.

# Chanakya Astra X 10.3 • daily assistant preview

The Home microphone accepts commands on compatible Android speech devices. The local Chat field also accepts a wake prefix. Tap Try a command, select a sample, edit and press Run. The selection alone performs no action.

| Try | Expected result |
| --- | --- |
| హే చాణక్య, ఉదయం ౬:౩౦ కి అలారం పెట్టు | Send 06:30 to Clock for the next occurrence |
| 25 నిమిషాల టైమర్ పెట్టు | Send a 25-minute timer request to Clock |
| టాస్క్ జోడించు Read chapter 2 | Save a task on the device |
| ఈరోజు కిరాణాకి ₹450 ఖర్చు చేశాను | Unlock, review Food and explicitly save |
| ఈ నెల ఖర్చు ఎంత? | Unlock and view the monthly expense breakdown |
| స్కామ్ చెక్: ఓటీపీ చెప్పండి | Local Guardian assessment |

Use the phone Clock to select a specific future day. The assistant does not infer a date for alarms. Guardian is a local text heuristic and does not verify senders. Use Check message in the local tab or the explicit prefix check scam: in Chat. Never paste real codes. Voice recognition quality, battery use and receiving-app behavior still require physical testing.

Run tests/DailyTest.kt with the other Kotlin checks. Play builds use code 103. See PLAY_RELEASE.md and business/README.md for configuration. The customer service is not deployed by installing the APK.

# Chanakya Astra X 10.2 • Android 16 release candidate

Read PLAY_RELEASE.md first. A production release needs the hosted service, approved public information and your registered upload key. Use the separate preview build for device QA. The preview requests a different set of permissions than the Play app. Do not use it to complete Play disclosure forms.

# Chanakya Astra X 10.1 • Android preview

Install over the V10 Preview signed with the same certificate. No app data reset is required. Home offers optional language and address setup. Profile lets you change it later. Existing language choices are kept. Not all tools are translated.

Try Chat → Ippudu time entha? or task add chay Study. Reading saved tasks and notes from local chat requires device authentication. Once cloud AI is enabled, use On device for local commands. Switching between the tabs keeps the unsent cloud question in activity memory. It is not saved across process death. After a failed request, edit the question before sending again. The app never retries a paid request automatically.

An unlocked foreground session shows text when the speech engine cannot play a reply. Short voice sessions can use an imported local model if cloud AI is off. Check actual speech synthesis, interruption, battery and lock-screen behaviour on a phone. Managed Gemini requires the V10 service setup below. No live deployment is bundled.

# Chanakya Astra X 10 • customer preview

Install over the matching V9 Preview. The preview keeps the preview9 package so local records can stay in place. Use the same signing identity for updates. Build with ./gradlew -Ppreview9 :app:assemblePilotDebug.

Home keeps Voice, Vision, Guardian, Tasks, Hands-free and More tools in reach. More tools includes Guru, Farmer, schemes and an unlock-protected briefing. Profile → Voice check reports microphone access, speech support and language. Chat runs basic commands without a model when cloud AI is disabled. Try 25 × 45, time, date, add task Study, list tasks or remember milk.

Deploy the matching business service first. In the pilot, set the owner-controlled HTTPS origin through Account. In Play, build with the origin as described below. From Chat use Continue with Google and then Return to Chanakya. If the browser does not open the app, use Enter code manually in the same app that started sign-in. The code expires after three minutes. Cloud AI remains optional. No production domain, provider key, payment account or live voice stream is included.

## Prior versions

# Chanakya Astra X 9 • customer AI preview

The Play build uses the business service for Gemini chat, transcribed voice questions and selected images. Customers sign in through the browser, enter the three-minute login code in Account, then choose Allow cloud AI. Chat restores the encrypted account session on launch. Use My AI usage to check quotas or Turn off cloud AI to stay local. After seven days sign out and sign in again.

The preview installs alongside V8 with its own local data. Build with ./gradlew -Ppreview9 :app:assemblePilotDebug. The pilot starts offline. For owner testing only, use Account → Set trusted HTTPS server with your deployed business service before signing in. Never use an untrusted server. The customer Play build embeds the public service origin via business/build-play.sh. See business/README.md for setup.

No Gemini key entry is needed. Direct Gemini Live streaming, private relay lights and private cloud speech are unavailable in this version. Use Tap to speak for one turn at a time. Other integrations such as custom Picovoice activation remain separate. The preview has no Play checkout.

## V8 historical notes

The following describes earlier versions. Follow the V9 instructions above for cloud AI, builds and sign-in.

# Chanakya Astra X 8.1 • Android pilot

The recovery APK installs separately. Keep V8 installed to retain its local data. No records or permissions transfer automatically. Build with ./gradlew -Precovery :app:assemblePilotDebug and run ./gradlew :app:testPilotDebugUnitTest for the launch test. The default pilot keeps its original application ID and requires the original signing key for updates.

## Explore the update

Home → Command Centre opens the V8 tools. Use Try a command before enabling the microphone. Some private tools require Android device credentials.

- **Voice and phone.** Try “my library”, “నా వ్యాపారం”, “Wi-Fi settings”, “study time”, “office mode”, “my finances”, and “family circle”. Experimental Telugu, English and Hindi switching needs Android 14+ and a compatible recognition service with language packs. Repeated recognition errors increase retry delays. Use configured Gemini Live for streaming conversations. Regular question answering still waits for the answer. Personal wake quality, speed, power consumption and effects of Android background restrictions need hardware tests.
- **Routines.** Build a command with optional focus timer, mute or normal speech and one destination. Say “routine exam prep” after creating “exam prep”. Review the sequence before it runs. Office mode mutes standard assistant replies and opens Calendar. Return to Normal voice when done. Wi-Fi and Bluetooth open system settings.
- **AI Twin.** Review a local suggestion based on recorded mistakes, due questions, battery and focus. Showing suggestions on Home is optional. It uses simple rules. No hidden profiling or predictive model is involved.
- **Knowledge Library.** Authenticate, import an individual text file or text-based PDF, then give the encrypted copy a unique name. Up to 10 documents, 120,000 characters per copy. PDF text extraction requires Android 15+, a file under 25 MB and uses the first 80 pages. For scans try Vision. Keyword search stays local. Review up to four relevant excerpts before sending to configured AI to generate five practice MCQs or explain a topic. A compatible imported offline model can use a shorter excerpt. Check generated answers against the original. Redaction is a heuristic and can miss details.
- **Screen Copilot.** Approve capture in Android, switch to your target and return for a preview. Select translation, debugging, form help, scam review or next-step guidance. Inspect the image before sending. Protected screens may be blank. It cannot operate other apps automatically.
- **Business.** Record sales and costs, maintain customer labels, adjust inventory manually, review recorded monthly net, export simple invoice PDFs and create calendar reminders. Stock is not automatically reconciled with sales. No tax calculation, bank feed or automated payment collection. Marketing drafts need configured AI.
- **Personal finance and career.** Add income, goals and subscription records. Expenses are recorded separately. Budget warnings appear in My money. Reminder alerts depend on saving in Calendar. Practice interview answers, optionally share redacted text for AI feedback and save reports. Résumé checks use keyword coverage only. Live voice needs Gemini access.
- **Family and calls.** Preview one-off reminders or budget invitations before choosing a recipient. Location sharing uses one approximate fix, not continuous tracking. Large controls are available in Family circle. Call notes are manual. Optional announcement reads an unverified default dialer notification title when unlocked in Normal or Driving mode. Unknown or numeric labels may receive a generic announcement. It needs Android notification access and local speech. It cannot verify caller identity, answer or record calls.
- **Avatar and privacy.** Choose the animated face or waveform. The face moves with assistant state, without phoneme tracking or 3D rendering. Permission history records up to 30 Android runtime permission prompt results after enabling. It is not a complete sensor access log. Support shows local app exit reasons on Android 11+ and offers user-controlled feedback sharing.
- **Accounts.** Encrypted backup now includes business data, goals, interview reports and routines. It excludes document copies and call notes. Consider customer privacy before backing up. Exported PDFs and text are unencrypted. Additional accounts and Play features require deployment. The AAB has no configured origin and is unsigned. Rebuild it with your HTTPS origin before signing.

## Pilot tests

Use fictitious records. Test permission denial, screen lock, microphone stop, wrong backup password, backup before replacement, duplicate document names, sample invoice totals, call announcement opt-out and cancellation of all sharing flows. Real device tests, Google sign-in, purchase tests, and commercial release review remain required.

## Previous release notes

# Chanakya Astra X 7.0 • Business pilot

This APK installs beside 6.0 as ai.chanakya.astra.business.testdrive. Keep the original app. Application storage and signing keys differ and there is no automatic migration. Test only with non-sensitive sample data. There is no subscription checkout in the standalone test APK.

Open Profile → Account and confirm the phone lock. Start by adding a sample task. Choose Encrypted file backup and enter a passphrase twice. Save the file with Android’s picker. Choose Restore encrypted file to preview available categories. Only the category you explicitly confirm is overwritten.

The cloud pilot is disabled until configured. See [business setup](business/README.md) for Google browser sign-in, account-linked encrypted backup, optional aggregate usage counts, the protected founder dashboard, Play subscription setup and remaining release checks. The Play flavor needs a trusted production origin and your own upload key. The server and app contain no provisioned accounts. No Play listing has been submitted.

The test APK was assembled with SDK 35 tooling. Kotlin tests include encrypted round trips, wrong passphrase handling and modified data rejection. The Play release bundle also built with Gradle 8.9. The unsigned evaluation AAB has no account origin. Rebuild with your deployed server origin and sign with your upload key. Live sign-in, hosting and billing require integration testing. The administrator preview file uses synthetic numbers.

## Previous version notes

# Chanakya Astra X 6.0 • Android test release

Install over the supplied Smart Desk 4.0 or 5.0 test APK. Keep the previous installation and its data. The package is ai.chanakya.astra.smartdesk. Test credentials and signing keys are excluded from this source tree.

## Five tabs

- Home has an animated voice orb, six shortcuts and direct access to hands-free setup and AI. The rim shows listening in green, thinking in violet, speaking in cyan, offline idle in orange, error in red and ready in blue or optional gold. Text labels describe voice state. Gold is an appearance choice. Change themes in Profile, including Daylight. Voice personalities guide responses without changing the underlying speaker model.
- Chat connects to your configured AI, Live or an imported local model. Incognito sends one typed question without standard chat history or personal memories. It cannot control provider retention. The microphone and Live session are separate from this one-question mode.
- Create Studio accepts your own content or requests a draft from the configured AI after review. Save drafts as projects. Export text, PDF, browser slides or ZIP snippets depending on format. Separate offline slides with a line containing three hyphens. Website and Android drafts require review and testing. ZIP export does not build or sign generated apps.
- My Life combines tasks, routines, mission steps, phone shortcuts, study, expenses and a recurring monthly spending limit. Add habits or milestones after unlocking. Tap a habit to mark today or undo it. Weekly AI review sends only the displayed study totals and instruction. Family reminders share an invitation through a user-selected app. There is no shared family database.
- Profile → Privacy Centre shows assistant session state and links to Android permissions. Use device credentials for personal records. Smart recall searches tasks, notes, project names and curated AI memories on this phone. Exported records are plaintext. Select individual categories to erase or use Android storage settings for a full reset. Deleting a local record does not erase previously exported copies or provider data.

## Phone checks

Try “my life”, “నా బడ్జెట్”, “my habits”, “smart recall”, “privacy centre” and “create studio”. Inspect compact screens, large text, TalkBack, all six palettes, offline launch, PDF rendering, voice permissions, lock transitions and background service behavior on real devices. Voice needs compatible on-device recognition. Connect your own Gemini account or configured relay for online features.

The app retains the existing Kotlin Android Views implementation. It does not ship a hosted account system, paid subscriptions, production analytics, a multi-user dashboard, cloud backup or a Play Store release. The included optional relay is for single-user testing. No live model or device performance guarantees are implied.

## Previous test release notes

# Chanakya Astra X 5.0 • personal Android test release

Install over the supplied 4.0 Smart Desk APK. Both builds share a package name and signing certificate. Do not uninstall 4.0 first. Older releases use separate app storage. The test signing key and personal service credentials are excluded from source.

## Phone walkthrough

- Home → My day → Unlock daily briefing shows saved tasks, next mission step, reviews due and routine times. Daily reminders offers a private briefing and UPSC sprint as scheduled steps. Notifications open Life Mode for review. Turn on Daily suggestions for local hints in My day.
- Say “daily briefing”, “study sprint”, “I feel tired”, “project developer”, “screen help” or “offline chat”. Smart Desk accepts typed commands. Mood suggestions require confirmation. Existing Memory controls let you explicitly curate persistent context for Gemini. Conversation history is session-only.
- Enable Follow-up voice in My day if nearby audio is safe to share. Regular standby can accept another command for up to 15 seconds after replies. Silence or recognition errors may end the window early. Use the notification Interrupt control during regular speech. For conversational audio use Gemini Live with a configured compatible account. Check the notification Stop control and lock-screen limits before relying on standby.
- Auto mode uses car UI mode, silenced ringer, focus timer and clock as cues. It cannot establish travel or actual meetings. No automatic driving interaction is started. Measure latency and power on your own handset. Timing indicators measure routing or complete answer generation, excluding voice capture and playback.
- Call shortcuts require Android notification access, notification permission and the optional switch. Only a current default-dialer call notification title is shown after consent and unlock. Caller identity is unverified. Use Phone to answer. No automatic speech or answering. Disable access in Android settings to revoke it.
- SMS access is optional and can be restricted. Pick one entry to inspect locally. The sensitive-text filter may block legitimate messages or miss private details. Remove private data before approving AI sharing. Paste a selected WhatsApp message manually. Always review recipients in the sending app.
- Civil services has six original statement exercises, a local scope-word check, mistake tracking, a rotating daily question and optional AI analysis of pasted past-paper questions. Focus sets a timer and selects a weak question. No official paper collection is bundled.
- Projects → Developer tools can inspect public GitHub root listings and save names locally. It cannot push, compile or run downloaded code. Use the existing Studio for drafts and ZIP export. Offline conversation requires a compatible imported model and uses a short excerpt from the last turn.
- The optional single-user relay includes a health route and input checks. No hosted service, account recovery or multi-user login is included. No API key is bundled. Device testing, live API verification, accessibility review and production security review remain outstanding.

Build with Android Studio and SDK 35. Standalone Kotlin test mains are under tests. Run python -B -m unittest in server for relay tests.

## Previous version notes

# Chanakya Astra X 4.0 • Smart Desk Android test build

Install alongside 3.0. This build has a different application ID (ai.chanakya.astra.smartdesk) and a test signature. No existing data, contacts or settings migrate. Stop the older microphone service before testing. Keep the old app for its data. Configure your own signing key for distribution.

## Start here

1. Open Home → Smart Desk → People. Unlock, add Amma, Nanna, best friend, Sir or Manager and choose one number. Forget a mapping from the same screen. Nicknames use the encrypted local vault.
2. Try “అమ్మకి కాల్ చేయి”, “అమ్మకి వస్తున్నాను అని మెసేజ్ పంపు”, “message Ravi saying I will be late”, “నా best friendకి message చేయి”, “missed calls”, “check SMS” and “my location”. Type the same commands to test without a mic. The contact picker works independently of optional directory search. Review the selected number. WhatsApp assumes +91 for a bare ten-digit number. Dial and send in the external apps.
3. Say “naku repu interview undi” and select the time. Save a project checklist, open the Calendar editor, review the next Clock alarm or practice with Gemini. Verify date and alerts in the receiving app. Calendar drafts can sync with your account. A reminder will not send a message.
4. Connect Gemini from Home. No API key is included. Selected text analysis, replies and translation ask before sharing with the configured service. Do not paste private codes. Keyword screening is incomplete. Normal voice mode can forward unmatched commands to Gemini when unlocked.
5. Voice needs Android 12+, a supported on-device recognizer and an installed language. Start standby while the app is visible. Background actions need notification review. Android power management and device policies can stop listening. Set up driving mode while parked.

## Scope and device checks

- Call and SMS permissions can be restricted. The app queries up to 30 recent metadata records and filters missed or unread entries. It does not read full message bodies. Use the original app or submit selected text. Optional notification access grants broad Android access. This feature counts current non-ongoing alerts by package on request. Counts do not measure unread messages. Revoke in Android settings.
- Location uses one approximate network fix or a recent fix. My meetings opens Calendar. Files preview the first 8,000 text characters. Review camera and screen consent separately.
- Voice scenes are selected manually. Meeting and Study mute regular voice replies, Night lowers speech, and Headset only checks connection before playback. This cannot guarantee routing or silence after disconnection. Live audio has separate controls. Battery saver skips remote speech and shortens the recognition timeout. Unplugged voice stops at 5% or lower. Battery figures describe the entire phone. Routing time excludes speech recognition, network, UI and external apps.
- Test on a phone before relying on wake detection, speech, permissions, live Gemini, battery, timing or intent handling. Exercise lock, permission denial, duplicate contacts, interruptions, offline use and low battery. No performance targets have been verified on hardware.

## Build and test

Open AstraX6 with Android Studio, SDK 35 and JDK 17. Build with ./gradlew assembleDebug. Standalone Kotlin main tests are under tests. Run the mocked server tests with python -m unittest from server.

## Historical notes • older releases only

# Chanakya Astra X 3.0 • Android test release

This update keeps the Hands-Free application ID and supports an in-place update from the supplied 2.2 test APK. Existing data stays in that application. Original Astra X 2.0 uses a different application ID.

- Home has a voice orb, hands-free setup, Gemini connection, Live, a mission card and quick access to Vision, Guardian and All tools. Calls and SMS are in All tools and Profile.
- Mission supports one encrypted seven-day plan at a time. Select a template and goal. Tap steps to update progress or hold to edit. Home hides the next step text by default. Enabling text displays it on Home. Saying “My mission” or “నా లక్ష్యం” opens Mission. Gemini coaching shares the displayed goal and step after confirmation, with the normal chat context.
- Create opens Project Studio. Export ZIP writes an unencrypted README, tasks, notes and snippets from language-labelled fenced code blocks. Review before sharing. Snippets are not compiled, tested or assembled into a runnable repository by the app.
- Memory separates local vault items from information shared with Gemini. Profile contains display name, eight response personalities, relationship, assistant language, theme and voice settings. Personality applies to future Gemini prompts and new Live sessions.
- The project uses Gemini and optionally an imported offline model. Additional cloud providers, automated inbox monitoring and family location sharing are not implemented. No Gemini API key is bundled. Run Connect Gemini from Home for an account test.

Verification covers Kotlin compilation, standalone tests, mocked relay calls, signed APK integrity and certificate comparison. Device layout, microphone behavior, live Gemini, call permissions and Android document export require phone verification.

# Chanakya Hands-Free 2.2

Home → Calls & SMS shows a local, device-credential-gated list of up to 30 recent calls or SMS senders. Tap Missed or Unread to filter those entries. To read actual messages, open the phone’s messaging app. The app queries only number or sender, time and type or read status. These lists are not stored or sent to AI. Do not share the screen with Gemini while checking sensitive information. Android restricts READ_SMS and READ_CALL_LOG. When access is unavailable, use the Phone and Messages shortcuts. This is a personal test build, not a Play Store release.

Home → Projects creates a local checklist and notes. Hold a step to remove it. Project storage uses the encrypted vault. Gemini planning sends the title after confirmation, and drafting sends the title plus your request. Review drafts before appending them to notes. Export creates an unencrypted text report at your selected destination.

Home → How are you feeling? lets you choose a feeling or try local keyword matching. The response style changes only after confirmation. The style is included in subsequent Gemini requests and new Live sessions until reset or process exit. It does not diagnose, infer emotions from a camera, or monitor conversations.

Try “Check my calls”, “Check my messages”, “My projects” or “Mood check”. Background requests require tapping the review notification. Unlock for private actions. No voice readout of SMS or caller data.


This test build uses application ID ai.chanakya.astra.handsfree and installs separately from Astra X 2.0. Data and connections do not migrate. Stop the old app’s microphone before testing. For voice commands use Android 12 or later with on-device speech recognition and the selected language installed.

1. Home → Hands-free → Start standby uses the existing recognizer or an optional configured wake engine.
2. For personalized detection choose Train my voice. In a quiet room record three consistent pronunciations of Chanakya. Pause after each one. The phone saves encrypted spectral templates, not raw recordings. Delete them from Hands-free. Voice similarity does not establish identity.
3. Approve microphone and notifications, then press Home. Say Chanakya, wait for the greeting, then say “time” or “సమయం ఎంత”. In personalized mode say the name separately. Standard mode also accepts a name and question in one utterance.
4. Standby returns after one answer. When locked, only time, date and arithmetic are available. When unlocked, unmatched questions can be sent to Gemini if connected. Actions needing approval use a notification that expires after one minute. The app never silently places calls or sends messages.
5. Use Stop in the ongoing microphone notification. Active listening holds a CPU wake lock and can drain battery. Restart standby manually after reboot, force-stop or service termination. Do not assume it works on every locked device. Calls, competing microphones, Android restrictions and battery policies can interrupt listening.

The personalized detector is a prototype. Test false triggers with conversation and background noise. Synthetic speech checks are not a substitute for a real phone test.


## 2.0 • Life Intelligence test release

- **Home → Connect Gemini** tests a direct personal API key for generateContent. Text setup does not verify the separate Live endpoint. Reconnect after the process exits. Do not share keys in chat or commit them.
- **Home → Live voice** uses a separate Gemini WebSocket session. Choose a voice, tone and compatible Live model. A supported account and quota are required. The default model ID is configurable. Private relay mode supports ordinary chat and TTS only. The Live session sends microphone audio to Google, including when minimized, until stopped or five minutes have elapsed. Screen sharing is a separate opt-in that samples frames at most once per 1.5 seconds after Android consent. Use headphones. Avoid private screens. Press End from the notification or Live screen. The existing Screen guide still sends just one frame after preview.
- **Life Mode** has a daily question target, weekly practice statistics and a widget. Build a daily routine by selecting a local time and steps. Saving at the same minute replaces that slot. Android reminders are inexact and may be delayed. Tap a reminder to choose actions. Use Clock for exact alarms. A calendar intent opens the device editor for a user-defined festival or event.
- **Study** generates 10,004 distinct numerical exercises across four arithmetic templates. Tests verify the arithmetic and four choices. These are not official exam questions. Adaptive rounds adjust numeric ranges. Study plans, current-affairs exercises from pasted news, interview feedback and mind-map outlines are model-generated.
- **All tools** includes role-specific prompts, local calculator, Village, offline text translation and short summaries using an optional model. Specialist prompts share one model. No independent background agents. The 13 language choices are language preferences for AI and speech where supported. Interface translation is partial.
- **Guardian** can decode an image of one QR locally without launching the result. Rule-based warnings are advisory. **Weather** sends the entered town to Open-Meteo, displays the first Indian match and a two-day forecast. Confirm the place. Data by [Open-Meteo](https://open-meteo.com/). Mandi and scheme shortcuts open official portals.
- **Settings** offers five palettes and a local wallpaper. Wallpapers are private app files, not encrypted vault entries. Avoid sensitive images. The orb draws projected particles and uses recognition levels for the waveform.

The APK uses a test signing certificate. SDK compilation, logic tests, mocked relay calls and signature checks do not verify real Gemini access, a physical device, provider quotas, OEM scheduling or microphone and projection behavior. Test before relying on the app. Older release notes below describe the standard voice engine and previous controls.
 
Home → Connect Gemini → Open Google AI Studio. Enter a personal key in the app only. Leave model ID blank to prefer an available stable Flash Lite model or enter a supported Gemini model. Test & Connect sends a small test request. After verification use Gemini Chat, Telugu example, voice or Vision. Keys stay in process memory. Reconnect after process exit. Home → All tools → Calculator supports two numbers or percentages offline. No provider keys are bundled.


Open this folder (the one containing settings.gradle.kts) in Android Studio. Install Android SDK 35, use JDK 17 and sync with Gradle 8.9. Initial sync needs internet access. On Windows run `gradlew.bat :app:assembleDebug` or on macOS/Linux run `./gradlew :app:assembleDebug`. The debug APK is built under app/build/outputs/apk/debug. This download contains source, not an APK. No personal keys, AI weights or custom wake models are bundled.

## Try the new controls

| Entry point | What it does |
| --- | --- |
| Home → Routines | Add a phrase for a preset. Try “exam time” → Study sprint, then say it with the app visible or type it in Actions. This starts a 25-minute timer and five questions. Other presets open a guided workflow. |
| Settings → Floating orb | Grant display-over-apps access, return and tap again. Drag to move, tap to open voice, double-tap for Vision or hold for Routines. Close via Settings or notification. Availability depends on Android overlay and background restrictions. |
| Screen guide | With AI configured, approve Android capture, select an app or switch within five seconds. Return within one minute, preview and discard or ask a question. One still per grant. No continuous screen monitoring. Protected windows can appear blank. |
| Voice | Tap the main orb during speech to interrupt and listen. The mic button stops voice. The listening animation uses the recognizer level. This is turn-based speech, not simultaneous two-way audio. |
| Study | The most common missed topic drives practice suggestions. Review intervals are 1, 3, 7 and 14 days. A mistake resets the interval. Use extreme-word checks offline and MCQ or mains feedback with Gemini. PIB opens in the browser. |
| Settings → Personal goals | Unlock and enter an optional profile used in future Gemini prompts. Clear the field and save to forget. No automatic profiling. |
| Guardian | Check pasted text, job offers, payment requests or coercive calls. One trusted number is stored encrypted. Calls require manual confirmation. No automatic SMS reading or QR decoding. |
| Routines → Village | IMD, AGMARKNET and PM-KISAN open external portals. Use Vision for selected images. No real-time data feed or automated weather alerts. |
| Routines → Niti | Try the career comparison, negotiation and interview prompts. These require Gemini. |
| Settings → Theme | Choose AMOLED gold or midnight blue. |

For on-device checks try granting and denying each permission, rotating the phone, cancelling screen capture, stopping voice, rejecting an action and using a device without an on-device recognizer. The Android 35 Kotlin compile and standalone tests do not establish phone compatibility. Before public distribution review the overlay special-use foreground service declaration and provider configuration.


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

Open the AstraX6 directory in Android Studio. Use SDK 35, JDK 17 and Gradle 8.9. The wrapper is bundled. No APK is included.

- Home has a live voice orb. Tap to start a conversation directly. Tap again to stop the microphone. Settings also offers wake-word standby. Both require Android 12+ with an available on-device speech recognizer.
- Today includes a silent 25-minute countdown that stores its end time locally. Add tasks here or by voice. Confirm your device credential to review tasks and notes. Completing a task removes it after confirmation.
- Settings saves the assistant language and address style. The UI is partially localized. Connect a personal Gemini key for this session to use Vision or Sarkari Mitra. AI requests share recent conversation context. Guardian opens safety information and a dialer shortcut.
- Screenshot protection is enabled in the app. Test with sample data.

## Device checks before release

Try microphone denial and retry, standby and direct talk, notification stop, switching languages, and missing on-device recognition. Check focus countdown after rotation and process restart. Test credential cancellation, duplicate tasks, changed lists and deletion confirmation. Check large fonts, TalkBack, camera cancellation and offline AI failures.

Kotlin compilation against Android 15 framework classes and the 26 existing JVM assertions were checked. Android packaging and physical-device behavior remain unverified.

