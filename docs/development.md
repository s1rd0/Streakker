[Streakker](../README.md) · [User guide](guide.md) · **English** | [Polski](development.pl.md)

# Streakker development

[Build](#build-from-source) · [Supabase](#configure-your-own-supabase-project) · [Tests](#tests) · [Sync](#sync) · [Flame and vibration](#flame-and-vibration)

## Build from source

The [published APK](../README.md) includes email sign-in. Each [release](https://github.com/s1rd0/Streakker/releases) includes its SHA-256 checksum. A fresh checkout builds in guest mode by default. To enable sync in your own build, [configure Supabase](#configure-your-own-supabase-project) before compiling.

1. Install JDK 17 or 21, Android SDK Platform 37.0, and Android SDK Build Tools 36.0.0.
2. Set `ANDROID_HOME` or add `sdk.dir` to `local.properties` in the project root.
3. Run the included Gradle wrapper from the project root. It downloads the required Gradle version.

**Windows PowerShell**

```powershell
.\gradlew.bat assembleLocal
```

**macOS or Linux**

```sh
./gradlew assembleLocal
```

The installable APK is at `app/build/outputs/apk/local/app-local.apk`. The `local` variant uses R8 optimization and the development signing key on your computer. An in-place update requires the same key that signed the installed app. A new local build usually has a different key from the published APK. The `release` variant requires your own signing configuration before distribution.

When adding interface text, update both the [English resources](../app/src/main/res/values/strings.xml) and the [Polish resources](../app/src/main/res/values-pl/strings.xml).

## Release channels

Push changes to `Master`. The [workflow](../.github/workflows/channels.yml) builds one APK per app push. The [planner](../.github/channels/plan.py) counts first-parent commits that touch production code, resources or build files. Test and documentation edits alone do not trigger release notifications.

| Branch | When it advances | Checks before publishing |
| --- | --- | --- |
| Master | Every push | Channel rules, unit tests and an optimized build |
| Nightly | At least 3 app changes since Nightly | Master checks plus Android lint for the release build |
| Stable | At least 9 app changes since Stable | Nightly checks, debug lint and the full device suite |

A build that passes the Stable checks also reaches Nightly and Master. The signing job uses the protected `apk-signing` environment. The workflow verifies the certificate and uploaded APK before advancing branches. It never force-pushes.

Stable starts with `1.10.0-alpha.1`. Set the repository variable `STABLE_STAGE` to `beta` for the next Stable build to start Beta 1. Both stages appear as prereleases on GitHub. All channels share a monotonically increasing Android version code.

Run **Actions → Android channels → Run workflow** on Master for a full test without publishing. To recover an untagged revision after a test-only fix, select `publish_pending`.

## Configure your own Supabase project

Skip this section if you use the published APK or only need guest mode.

1. Apply the [sync migration](../supabase/migrations/20261226123500_streakker_sync.sql) to a new Supabase project.
2. Enable email sign-in, new account registration, and email confirmation. In **Authentication → Emails → SMTP Settings**, connect a [custom SMTP provider](https://supabase.com/docs/guides/auth/auth-smtp). New projects on the Free plan [need custom SMTP to edit email templates](https://supabase.com/changelog/46599-changes-to-email-template-customisation-on-free-tier).
3. In **Authentication → Emails → Templates**, update both **Confirm signup** and **Magic link or OTP**. Set the subject to `Your Streakker sign-in code` and paste the [English HTML](../supabase/templates/code.en.html) into each template. Keep the `{{ .Token }}` placeholder so the email contains a [one-time code](https://supabase.com/docs/guides/auth/auth-email-passwordless). You can also use the [Polish template](../supabase/templates/code.pl.html) in your own project.
4. Set the `SUPABASE_URL` and `SUPABASE_PUBLISHABLE_KEY` environment variables, or add the following entries to your local `local.properties` file. Replace both placeholders with values from your project.

   ```properties
   supabase.url=https://your-project-ref.supabase.co
   supabase.key=sb_publishable_YOUR_PUBLIC_KEY
   ```

5. Build the app, sign in with a new address, sign out, then sign back in to check both email templates.

Use only a publishable key in the Android app. Keep management tokens, administrative keys, and SMTP credentials out of the app and source control. Git ignores `local.properties`.

### Brevo SMTP settings

If you use [Brevo](https://help.brevo.com/hc/en-us/articles/7924908994450-Send-transactional-emails-using-Brevo-SMTP), enter these values in Supabase.

| Setting | Value |
| --- | --- |
| Sender | A [verified sender address](https://app.brevo.com/senders) and the name `Streakker` |
| Host | `smtp-relay.brevo.com` |
| Port | `587` |
| Username | The **Login** value in the [Brevo SMTP panel](https://app.brevo.com/settings/keys/smtp). It can differ from the sender address. |
| Password | A dedicated [Brevo SMTP key](https://help.brevo.com/hc/en-us/articles/7959631848850-Create-and-manage-your-SMTP-keys) |

<details>
<summary>Troubleshoot email delivery</summary>

If Supabase accepts a request but the message never arrives, check the spam folder and the Brevo transactional email log. Brevo disables SMTP keys after 90 days without a successful send, even when **No expiration** is selected.

If Brevo reports a blocked IP address, check [Security → Authorized IPs](https://app.brevo.com/security/authorised_ips). The connection originates from Supabase Auth. Check the key ID and request time in the Brevo notification before authorizing a verified source. Adding the address of your phone or computer will not help. Brevo shares its [IP allowlist](https://help.brevo.com/hc/en-us/articles/5740111683858-Authorize-and-block-IP-addresses-for-API-and-SMTP-security) across API and SMTP keys.

</details>

## Tests

Run the unit tests and Android lint from the project root.

```powershell
.\gradlew.bat testDebugUnitTest lintDebug
```

For the Android UI tests, connect a test device or emulator with vibration support and system haptics enabled.

```powershell
.\gradlew.bat connectedDebugAndroidTest
```

On macOS or Linux, replace `.\gradlew.bat` with `./gradlew`.

- **[Milestone tests](../app/src/test/java/pl/streakker/app/MilestonesTest.kt)** check unlock dates, missed days and merged histories. [Device tests](../app/src/androidTest/java/pl/streakker/app/MilestoneDeviceTest.kt) check gold and rainbow colors, previews and restored badges.
- **UI tests** use isolated test data. They cover widget resizing, profile counters, calendar gestures, tab switching, streak editing, haptic settings, and the flame preview. They also check color fill in both motion modes, early release, and duplicate check-ins.
- **[First sign-in tests](../app/src/androidTest/java/pl/streakker/app/FirstHabitTest.kt)** cover naming a first streak, restoring a session with guest history, copying data only after confirmation, reconnecting after an interruption, and concurrent edits on another device. Sign-in tests also cover returning from the email app and entering an existing code. HTTP tests use a local server and send no email.
- **[Database isolation tests](../supabase/tests/isolation.sql)** check permissions and revision handling in a transaction that rolls back at the end.

## Sync

Streakker saves locally right away. While signed in, it syncs names and completed dates after edits, when you return to the app, when the connection comes back, and once a minute while the app is open. In **Settings → Account** you can check the status, tap **Sync now**, or **Sign out** on this device.

Supabase uses row-level security to keep accounts separate. Each write checks the previous revision. If two devices edit the same history, Streakker combines completed dates and respects deletions. If both rename the same streak, the name already saved on the server wins.

Streakker encrypts session tokens with a key from Android Keystore. It keeps the email code in memory only during sign-in.

## Flame and vibration

The hold starts one continuous vibration. Lift your finger before five seconds to cancel it. Once the bar fills, the vibration follows the jump even if you have already lifted your finger.

| Time after the bar fills | What happens |
| --- | --- |
| 310 ms | The flame takes off as vibration reaches its peak. |
| 660 ms | At the top of the jump, the vibration feels lightest. |
| 1,010 ms | The flame lands with a heavier beat and the counter changes. |
| 1,250 ms and 1,360 ms | Two short taps confirm the check-in as the flame rebounds. |

**Settings → Reduce motion** keeps a smooth, flat edge on the rising color and turns off sparks, swaying, jumps, and tab animations. Canceling a hold restores the gray flame immediately. Completing one updates the count right away with a short confirmation.

<details>
<summary>How Streakker adapts to your phone’s vibration motor</summary>

On OPPO phones, the **System** style sends interface events through [Android’s haptics API](https://developer.android.com/develop/ui/views/haptics/haptics-apis). ColorOS selects the available O-Haptics effect. Streakker leaves system settings unchanged.

For the flame, Streakker checks for `HapticPlayer` and `DynamicEffect` on compatible OPPO devices. These vendor extensions can play one HE pattern with changing strength and frequency. Availability can vary between ColorOS versions. No extra permissions are required.

Depending on the hardware, the app can also use [Android vibration envelopes](https://developer.android.com/develop/ui/views/haptics/custom-haptic-effects), the motor’s [frequency profile](https://developer.android.com/reference/android/os/vibrator/VibratorFrequencyProfile), or amplitude control. On phones with only on/off control, the motor runs at a steady strength until takeoff, pauses during the jump, and resumes for the landing and two taps. Interface styles on these phones vary in duration and rhythm.

</details>

<details>
<summary>How the flame animation works</summary>

Jetpack Compose draws the flame with animated Bézier curves. The yellow center rises ahead of the orange edges. The tip lights up just before the jump. A full hold produces 168 sparks and seven brief flares, with more sparks appearing each second. If you release early, the remaining sparks drift upward and fade while the color recedes in under 330 ms.

Moving your finger over the flame steers the tip and shifts the highlight. Cards and buttons respond at the point of contact and use pressure data when the screen provides it. A monotonic clock measures the hold independently of the display refresh rate.

On Android 13 and later with hardware acceleration, an [AGSL shader](https://developer.android.com/develop/ui/views/graphics/agsl/using-agsl) blends gray into the flame colors. Other devices use a [compatible gradient](https://developer.android.com/develop/ui/views/graphics/hardware-accel). Streakker [requests a high refresh rate](https://developer.android.com/reference/kotlin/androidx/compose/ui/preferredFrameRate.modifier) during holds, ignition, and tab transitions. Android chooses the actual rate, and the request ends when the motion stops.

</details>

## Badge artwork

Only the `debug` build offers **Try this milestone** in the badge details. Use it to test the animation and haptics without changing streak history. In `local` and `release`, the celebration plays when a habit first reaches the milestone.

Edit the [badge SVGs](../app/src/main/badges) directly. The Gradle task `badgeVectors` converts them to Android drawables. Keep the named groups in `badge_phoenix.svg` so the wings, covers, body and tail can move independently. [PhoenixFlight](../app/src/main/java/pl/streakker/app/PhoenixFlight.kt) sets the timing for the animation, counter and vibration.

## Typeface

Streakker includes Plus Jakarta Sans under the [SIL Open Font License 1.1](../app/src/main/assets/PlusJakartaSans-OFL.txt).
