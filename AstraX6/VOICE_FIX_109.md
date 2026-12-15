# Chanakaya 10.9 • pilot voice fixes

Install over the matching 10.8 Pilot. Test with automatic SOS switched off. Check the dashboard and microphone notification, then turn Voice service on and say Chanakaya. Wait for the response before speaking.

- Offline commands in English use the additional US English Vosk model. Wake detection and the standby SOS grammar keep the Indian English model. Both are bundled in the ZIP and APK. For a GitHub checkout run `python3 prepare_vosk.py` before building. The extra model adds about 40 MB compressed, requires storage for extraction and increases memory use. Initial offline startup may take longer.
- Try Where is my phone and stop the sound from Home. Try Set alarm for six AM and check the system Clock. Online commands still depend on the Android recognizer. The offline time grammar accepts quarter-hour steps.
- For a configured AI session, unlock the phone and say Ask Gemini followed by your question. Only explicitly prefixed questions enter this path. Stop listening returns the microphone to Android. Gemini Live streaming still requires its own supported configuration. Switching into Live ends Vosk and voice SOS with confirmation. Turn Voice service back on after ending Live. Do not use Live if you need voice SOS to remain armed.
- Home tracks the Vosk phase independently of the regular speech service. Manage hands-free opens its controls. The status represents service state. Android can still restrict actual microphone access.
- The local experimental call monitor recognizes additional spoken initialisms. It cannot be relied upon for active call audio. Misclassification is possible, including opt as OTP. No call is rejected based on speech.

## Verification

13 JUnit tests and 18 standalone Kotlin suites passed. Synthetic desktop Vosk audio recognized the two finder phrases, six AM, six thirty PM, torch commands, battery status, OTP, CVV, PIN, digital arrest and bank block. These samples say nothing about real speaker accuracy. Device microphone access, backgrounds, UI behavior, alarms and Gemini network responses still require phone testing. No real SMS or calls were sent. The pilot uses the existing local test certificate and direct SDK toolchain. The Play flavor excludes the pilot voice services.
