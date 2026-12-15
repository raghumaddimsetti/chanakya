# Chanakya Astra X 10.4 • release checklist

**Decision • Internal QA only.** The reference bundle is unsigned and contains no production origin. Rebuild it with the deployed account service before release. The preview APK is a separate app ID and cannot be submitted as the Play build.

## Day 1 • owner and service

- Check the Play Console dashboard for production access, package ownership and the highest uploaded version code. This project uses ai.chanakya.astra.business and code 104. Confirm the app signing and upload identities.
- Deploy the business service using business/README.md. Use an HTTPS domain, persistent database, private admin access, monitored support inbox and server-side secrets. Verify the Google OAuth callback, account deletion, consent, signed-out state and a real Gemini text and photo response. Keep keys out of chat and source control.
- Review the privacy notice, account deletion page, data safety form, content rating, age audience, app access, ads declaration, billing and foreground-service declarations. Provide review instructions and access to gated flows. Verify microphone, screen capture and floating shortcut declarations match actual usage.
- Rebuild via business/build-play.sh. Inspect the configured AAB, sign it with the registered upload key and start with Play internal testing.

## Day 2 • real devices

- Use Play-installed builds on Android 12, 15 and 16, including a 16 KB device or emulator. Test first install, back navigation, app upgrade, rotation, low memory, offline start and permission refusals.
- Verify Telugu and English recognition, headset routing, stop and interrupt, locked-screen restrictions, an idle battery run and revoking microphone permission. Verify the voice notification stops recording.
- Check Gemini outage, expired session, quotas, report submission and receipt in the private dashboard. Verify deletion from both app and browser. Test subscription purchase, restore and cancellation with Play license testers.
- Review crash and ANR reports. Do not promise the public date before production access and review approval.

## Listing draft for the configured build

**Name** Chanakya Astra X

**Short description** Manage tasks, study and ask voice questions in English, Telugu and Hindi.

**Description** Organize tasks and notes, check the time and calculate on your phone. Try study tools, focus sessions and a daily briefing. Choose how Chanakya addresses you. Voice features require a compatible Android speech service and language pack. Optional cloud AI uses a signed-in account and internet access. Review AI answers before relying on them. Daily limits apply.

**Release notes** Updated Android 16 navigation, added AI feedback and made account deletion easier to find.


## Voice call device checks

Verify first-time permission refusal, saved nicknames without contacts access, duplicate contacts, locked screen, silence, negative responses and the SIM picker. Use only a consenting test recipient. Update the privacy notice and Play disclosures for the Phone and optional Contacts permissions. Test alarms with an installed Clock application and check the actual saved time.
