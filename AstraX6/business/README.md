# Business service · private pilot

This is separate from the single-user AI relay in ../server. The test APK supports encrypted files independently. Do not put server secrets, Play credentials or a signing key into this repository, an APK or a chat.

## Account setup

1. Use a dedicated HTTPS domain. Create a Google OAuth web client with the exact redirect URI https://YOUR-DOMAIN/callback. Set the consent screen and test users. The service requests only openid. Account IDs use a hash of the provider subject. The browser displays a one-use three-minute pairing code. App sessions last seven days. A new sign-in creates another session.
2. Provide PUBLIC_ORIGIN (your HTTPS origin, no path), GOOGLE_CLIENT_ID, GOOGLE_CLIENT_SECRET, COOKIE_SECRET (random, 32 or more characters) and SUPPORT_EMAIL (public support contact) plus ADMIN_PASSWORD (random, at least 24 characters) through a private deployment secret manager. Use ASTRA_DB for a persistent SQLite file. Keep the database and server backups private. SQLite 3.38+ and Python 3.12 are recommended.
3. Build the included Dockerfile and mount a persistent volume at /data writable by UID 12001. Terminate TLS, cap bodies at 4 MiB, rate-limit login, pairing, backup and admin routes and suppress request headers, bodies and callback queries in logs. Restrict /admin to a private network with a separate identity gate before use. A single process with four threads is intended for private tests.
4. Open /admin with username founder and the configured password. Counts come from the live database. Only voluntarily submitted AI report text is shown alongside aggregate statistics. Do not copy reports into public tools. Usage is off by default. The service counts distinct opted-in accounts per tab and UTC day. Old rows are pruned on later events. Daily scheduled pruning and monitoring are needed before public deployment.
5. In the test app, open Profile → Account → Set trusted HTTPS server. Use your own domain only. Select Google sign-in, complete it in the browser, return to Account and enter the one-time code. Never send the code to another person. Test account deletion, opt-out and sign-out before inviting anyone.

## Backups

The app seals tasks, notes, project records, mission, habit timeline, budget and expenses with AES-GCM and a passphrase-derived key before file export or upload. The server cannot reset a lost passphrase. Use a long unique passphrase. The payload limit is under 3.9 MB encoded. Restore replaces one category at a time. Contacts, credentials, wake audio, raw messages, AI history, personal memories and device preferences are excluded. Local records remain on sign-out. On a shared phone erase local data before switching users. Account deletion removes account rows, cloud snapshots and usage data. It does not cancel Play subscriptions or erase exported files.

## Play release work

- The package ai.chanakya.astra.business is proposed. Check availability first. If changed, update service.py and app/build.gradle.kts together. The side-loaded test package ends in .testdrive and cannot purchase. The Play manifest excludes SMS and call-log access. Review all foreground services, notification access, overlay permissions, microphone use, data safety and native library compatibility before submission.
- Use Play Console to create subscription astra_plus with auto-renewing monthly base plan monthly. Set actual regions, pricing and terms there. Plus adds a second encrypted cloud snapshot. Existing snapshots remain downloadable after expiry. Verified Plus also raises daily AI limits. No price is hardcoded. Grant the backend workload identity the necessary Android Publisher permissions for this app via Google application default credentials.
- Use a dedicated upload key you control. Build an unsigned AAB with ./gradlew :app:bundlePlayRelease -PastraOrigin=https://YOUR-DOMAIN then sign using your release pipeline. Check the current target SDK and billing library requirements before uploading. Test first on a Play internal track with licensed test accounts. Confirm sign-in, purchase, pending payment, cancellation, restore, refunds and acknowledgement. Restore purchases refreshes the server record. This prototype has no real-time developer notifications or automated refund reconciliation. An early revocation can leave stale access until verification or recorded expiry. Implement lifecycle reconciliation before charging customers.
- Prepare a public privacy policy and external account deletion process, listing, screenshots, content ratings, support contact and reviewer access. No public listing, release signing, hosting, purchase or submission is performed here.

## Verification

Install requirements in an isolated environment. Run python -B -m unittest from this directory. Tests simulate Google responses and entitlement grants with temporary data. They do not make purchases or contact Google.

## V8 pilot changes

Authenticated accounts may request a referral code in Account → Invite & rewards. Acceptance is voluntary and limited to one inviter per account. Self-referral is rejected. The reward is a supporter badge, with no money or automatic paid access. Deleting an account removes associated invitations and referral relationships. Update privacy disclosures before enabling this service. Support feedback uses Android sharing, not an automatic support ticket.

The Play adapter accepts monthly base plans named monthly, student, family or business on the existing astra_plus product when Play makes them available. All are single-account variants with the same second backup slot. There is no student status check, family seat management or team billing. Do not advertise eligibility or shared benefits. No plans have been provisioned.

The dashboard shows accepted invitation count and up to 12 manually reconciled monthly INR payouts. Run python settlement.py YYYY-MM NET_INR on the configured service host to insert one monthly total. Duplicate months are rejected. No automatic revenue feed is connected. In the Docker image the command is available alongside service.py.

## V9 customer AI

Deploy this service with managed.py. Configure GEMINI_API_KEY privately in the hosting secret manager and set GEMINI_MODEL to an available short model ID supporting generateContent. Optionally set GEMINI_VISION_MODEL for photos. Keep the key out of client builds, repositories, logs and chat. A missing key or model disables AI. Use a separate restricted project, set provider quotas and billing alerts, and test with a staged customer before distribution.

Authenticated POST /api/usage returns plan, daily usage, photo count and configuration readiness. Readiness does not check upstream billing. POST /api/ask accepts alternating text turns ending in a user turn, the app system instruction and at most one final JPEG. Only generated text is returned. Server-selected models and a 1024 output token cap apply. Standard browser sign-in and Play verification are described above.

Free allows 20 forwarded requests including up to 3 photos per IST day. Verified unexpired Plus allows 300 including up to 100 photos. AI_DAILY_CAP defaults to 1000 forwarded attempts across accounts, including failures. Zero disables forwarding. Attempts reserve quota before the upstream call. These are request counts, not a currency budget. All workers must share the same persistent SQLite database. No automatic retries on ambiguous upstream failures. Test with python -B -m unittest from this directory before deploying. Use the Play build script from the business folder after setting ASTRA_ORIGIN to the public HTTPS origin.

## V10 sign-in

Update this service before the Android client. Continue with Google sends a per-attempt SHA-256 challenge. The browser presents a Return to Chanakya link and a manual fallback. Both require the initiating app's locally encrypted verifier to finish. The original code-only flow remains available for V9 clients. Check sign-in, cancellation, expiry and manual fallback with a real OAuth test account before release. Do not log links or request bodies. Only install one version that handles the return link at a time or select the initiating app.

## 10.2 deployment checks

Set SUPPORT_EMAIL to the monitored public address and review templates/privacy.html against the deployed provider contracts, developer identity, backup retention and app configuration. Publish /privacy and /delete-account on your public origin. Never expose the founder dashboard publicly. Review recent reports on /admin. Only the description supplied by the reporter goes to that view. App-side reporting is under Chat, More tools and Privacy Centre for signed-in accounts.

Use the public URL with no trailing slash as ASTRA_ORIGIN. Run sh business/build-play.sh from the Android project folder. The script checks the privacy and deletion pages and Google login redirect before building. It does not exercise the full OAuth or AI flow. To inspect the resulting bundle, use python business/check_bundle.py app/build/outputs/bundle/playRelease/app-play-release.aab PATH_TO_BUNDLETOOL_JAR on Linux with readelf and Java installed. Sign only the configured result using your own upload key.

## Render pilot without a custom domain

1. Use a Google OAuth **web application** client for this service. The Gemini account and the OAuth client serve different purposes. Keep credentials out of GitHub and chat.
2. In the Render dashboard choose New, Blueprint, select this repository and the hands-free-2-1 branch. Use render.yaml at repository root. Review Singapore region, Starter compute and 1 GB persistent disk costs before confirming. This blueprint is for a small single-instance pilot.
3. Enter GOOGLE_CLIENT_ID and GOOGLE_CLIENT_SECRET for the web client, GEMINI_API_KEY, GEMINI_MODEL (a short generateContent model ID enabled for your project), and SUPPORT_EMAIL in Render. The global cap starts at 100 forwarded attempts per IST day across all accounts. Set provider quotas separately. Automatic code deployment is off.
4. Copy the generated HTTPS service address. Register that exact address followed by /callback on the OAuth web client. Configure the consent screen and test users. The service uses RENDER_EXTERNAL_URL automatically unless PUBLIC_ORIGIN overrides it. Check /healthz, /privacy and /delete-account. Health checks the database only.
5. On the pilot phone, choose Profile → Account → Set trusted HTTPS server. Enter only the generated HTTPS origin, go to Chat and sign in with Google. Verify a Gemini answer, reporting, account deletion and data persistence after restart with a test account. Admin is intentionally disabled until private access is available. Configure restricted dashboard access and a report review process before public use.
6. The Play build needs this URL compiled in. Follow PLAY_RELEASE.md. Billing verification still requires separate Play Developer API access. This blueprint does not create a Play account, configure billing or sign the Android app.
