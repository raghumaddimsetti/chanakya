# Chanakya AI Assistance · Stage 1

Native Android Kotlin, minimum Android 8. On first launch choose one of five roles. Talk opens a Telugu voice session by orb tap or deliberate double shake. The sensor is scoped to the visible Talk tab. Two acceleration peaks above 2.8 g, separated by a drop below 1.5 g and 100–650 ms apart, trigger one session with a 2.5-second cooldown. These defaults require walking and shake trials on target phones. Build & Life includes mode selection and optional trusted-contact setup. Vision Eye currently provides a voice navigation hint.

## Build and run

Use JDK 17, Gradle 8.9, SDK platform 35 and Android build tools 35.0.0. Install Python 3 and espeak-ng with Telugu voice data. Run from the repository root:

    python3 tools/generate-offline-audio.py
    gradle :app:assembleDebug
    adb install -r app/build/outputs/apk/debug/app-debug.apk

GitHub Actions performs audio generation and the Gradle build on each push. Download chanakya-debug-apk from the successful run's Artifacts. Generated recordings and the text are available without a network connection. Recognition depends on an installed Android recognizer supporting Telugu. The mic permission is requested on first use.

## Gemini relay

Use Node 22 or later. From backend/, copy .env.example to .env and supply GEMINI_API_KEY. Start with:

    node --env-file=.env server.mjs

Default bind address is 127.0.0.1:8080. Put the relay behind HTTPS for Android access. HOST, PORT and GEMINI_MODEL are configurable. In a hosted deployment inject GEMINI_API_KEY as a runtime secret. If deployment is performed by GitHub Actions, map the GitHub environment secret to the server's secret store. The APK job does not need it. Set repository Actions variable CHANAKYA_API_URL to the full HTTPS /reply URL, or export that variable before a local build. An empty endpoint or unavailable relay invokes the local response. The relay is a pilot service with a per-process request cap. Restrict access to testers at your gateway before exposing it publicly.

## Device acceptance checks

Test a fresh install, welcome speech, all five role choices, persistence after relaunch, all tabs, denied and granted microphone permission, TalkBack navigation, network loss and missing credentials. Compare normal walking with deliberate shakes on each target phone. Test switching tabs or locking the screen during listening and requests. To exercise emergency alert cancellation, enroll a consenting test contact and cancel the timer. Leaving the activity cancels pending alerts. SMS submission requires device permission and carrier service. Delivery is unconfirmed. Crisis and scam matching runs on-device before the relay and is limited to its listed phrases.

## Stage 3 · Pre-Scam Guard

Open Scam Guard from the home tabs. Paste text, choose an image using Android's document picker, use the Google Play services QR scanner, or dictate a call description in Telugu. Review the input and tap Analyze. QR payloads are treated as text. Only the selected evidence goes to the configured relay. Device speech recognition and QR scanning depend on compatible installed services.

Deploy the updated Node relay with both /reply and /analyze at sibling paths. Keep CHANAKYA_API_URL pointing at /reply. Missing credentials, an unreadable image, network failure and unexpected model responses yield a local caution unless a strong local text pattern triggers red. Green is a qualified assessment. Red exposes the 1930 dialer. Telugu alert clips are packaged during the APK build and honor the phone's media volume.

The opt-in shield uses the system overlay grant and a user-visible foreground service. Disable it inside Scam Guard or from its ongoing notification. Night Guard uses device local time, a visible reminder in Scam Guard and an inexact nightly notification. Android may delay the notification or suppress it if notifications are disabled. The feature never intercepts calls or payments. Test overlay grant/revocation, notification denial, the 23:00 and 04:00 boundaries and audio volume on a handset.

Run relay validation tests with node --test backend/scam.test.mjs.

## Stage 4 · Vision Eye

From Vision Eye select scene, medicine label, Indian currency, document, or crop leaf. Tap the preview/capture button or tap Voice command and say “Chanakya, na mundu emundo cheppu” or “Panta aaku chudu”. The same two commands also work in a user-started Talk session. A capture sends a bounded, metadata-stripped JPEG to the sibling /vision relay endpoint. Deploy the updated backend with GEMINI_API_KEY and build with CHANAKYA_API_URL pointing to /reply. No frames are stored by the app. Vision results use native Telugu TTS. Without a configured relay or working connection, a bundled Telugu clip and SOS dialers remain available.

Stereo depth uses a separate foreground-only rear-camera DEPTH16 session on compatible Android phones. The phone must be upright and facing forward. High-confidence nearby samples are grouped into left, centre and right zones, with faster pulses for closer surfaces. Use stereo output for direction. This does not detect every hazard, including drops and transparent surfaces. No reliable reading or incompatible hardware supplies no clearance information. Keep using established mobility aids. Test cue orientation with a stationary user before any mobility trial. Currency reading does not authenticate banknotes, medicine transcription needs pharmacist confirmation, and crop suggestions need expert confirmation.

## Stage 5 · Build & My Life / My Circle

Use Telugu dictation or type the item/expense/reminder, then review the amount and quantity before saving. The local catalog and bill use decimal arithmetic. Voice reminders open an Android date and time picker and use scheduled notifications. Morning Bulletin requests a town forecast and dated district mandi observations from the sibling /bulletin endpoint. Deploy the updated relay, set DATA_GOV_IN_API_KEY for AGMARKNET, and use the Open-Meteo endpoint appropriate to your deployment license. Scam guidance in this version is a bundled prevention advisory. When source access fails, the unavailable source is identified.

“Chanakya, record cheyi” opens a visible consent screen. Recordings end on leaving the screen. Evidence audio, start/end UTC and an optional contemporaneous GPS fix stay in private app storage. Select a recording to prepare a Telugu/English complaint template for user review. No filing is made. The family voice demo plays the consenting speaker’s original clip. It does not synthesize an imitation.

My Circle stores up to three family numbers. The first number is also the existing crisis/SOS contact. On an elderly parent’s device, opt in to Raksha Kavach and grant SMS permission to submit alerts after RED scam results. Duplicate results within one minute are suppressed. SMS submission does not confirm delivery. Delete All My Data uses Android’s app-data reset. Previously exported data, carrier messages and third-party processing are outside its scope.

Distribution status: CI produces a debug APK. Before a Play release, configure the production backend and signing, validate Play eligibility for restricted SMS and overlay use and run device acceptance tests (dual SIM, denied/revoked permissions, phone locking during capture, notification timing, Telugu speech, depth-hardware capability, family-alert cancellation and offline flows).

## Hands-free Telugu voice mode (0.6)

Enable Alexa Mode from the visible home screen. Android 12+ and a working installed on-device Telugu recognition service are required. The microphone foreground service shows a persistent Stop action. Wake detection occurs on the phone. Only the recognized command after activation goes to the selected Gemini endpoint. Android may play recognition tones or end sessions; the app restarts sessions with bounded error backoff and stops on persistent errors. Continuous recognition consumes power. Normal orb and shake use remains available with Alexa Mode off.

For lock-screen controls, opt in under My Circle & Privacy and allow full-screen notification access if Android offers it. Android decides whether to surface the activity or notification. Voice responses work independently of that UI decision. Evidence recording retains foreground consent and GPS permissions; personal navigation and family contact details require unlocking. Keep the phone's media volume and lock-screen voice privacy preferences in mind.

My Circle & Privacy accepts a personal Gemini key encrypted using Android Keystore. An empty entry removes the personal key. Talk requests prefer the personal key, then an explicitly configured private developer build key, then the existing HTTPS relay. The shared Actions APK ships with an empty BuildConfig.GEMINI_API_KEY. A developer-only build may set CHANAKYA_EMBED_PRIVATE_KEY=true and GEMINI_API_KEY; anyone receiving that build can extract its key. No key is needed to build the shared APK. Relay error details require the updated backend.

Handset acceptance: verify wake pronunciation with screen on/off, session restart after silence, the Stop action, Telugu model availability, microphone privacy toggle, lock-screen grant denial, spoken Gemini response and API errors, and microphone handoff to the recorder. Screen-off availability varies by device and speech provider.
