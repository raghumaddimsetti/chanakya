# Smart permissions integration

Open AstraX6 with Android Studio, JDK 17 and SDK 36. Select pilotDebug for internal tests. Run these commands from AstraX6 on a connected build machine.

```sh
./gradlew :app:assemblePilotDebug :app:assemblePlayDebug :app:testPilotDebugUnitTest :app:lintPlayDebug
```

After successful account pairing, Business7 opens PermissionOnboarding once per installation until Finish setup is chosen. The separate cloud consent dialog remains independent. The Smart permissions button near Android settings reopens setup without login. This screen does not start any service automatically. Turn on Hands-free separately while the activity is visible. Keep the existing foreground notification and Stop control.

Main declares microphone, contacts, calls, SMS history and overlay. Pilot adds incoming SMS, phone state, direct battery exemption and an accessibility button shortcut. Phone state and incoming SMS are permission tests only. No call termination, SMS receiver or automatic scanning was added. Android or the installer may restrict SMS access. Do not use these test prompts in a consumer release. Play removes SMS and call log access, omits the shortcut and phone state, and opens the general battery settings list. Review every feature and applicable Play policy before publishing.

## Device checks

- Verify Skip and Finish while offline, denial, permanent denial, one-time microphone, rotation, returning from Settings and revoked grants. The final summary reads live state. A permission grant does not prove hardware support or feature availability.
- Verify the shortcut on a supported device by enabling and assigning the accessibility button. Do not override restricted settings. Verify overlays and power exemptions independently.
- On Xiaomi, Vivo, Oppo and Realme compare the manual hints with the actual OS version. AutoStart has no universal public verifier. It does not start the microphone after reboot. Check screen-off operation and explicit Stop with and without optimization.
- Check the merged Play manifest and confirm neither SMS permission, direct exemption nor accessibility service is present.
