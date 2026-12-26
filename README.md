<p align="center">
  <picture>
    <source media="(prefers-color-scheme: dark)" srcset="docs/streakker-dark.svg">
    <img src="docs/streakker-light.svg" width="460" alt="Streakker">
  </picture>
</p>

<p align="center">
  <a href="https://github.com/s1rd0/Streakker/releases/download/v1.8/Streakker-1.8.apk"><img src="https://img.shields.io/badge/Download-APK-CC4B0C" alt="Download the Streakker 1.8 APK"></a>
  <a href="https://github.com/s1rd0/Streakker/releases/latest"><img src="https://img.shields.io/github/v/release/s1rd0/Streakker?label=Release&amp;color=0969DA&amp;logo=github&amp;logoColor=white" alt="Latest release and SHA-256"></a>
  <a href="#build-from-source"><img src="https://img.shields.io/badge/Android-8.0%2B-228043?logo=android&amp;logoColor=white" alt="Android 8.0 or later"></a>
  <a href="#haptics"><img src="https://img.shields.io/badge/Haptics-6_styles-7750BD" alt="Haptics · 6 styles"></a>
  <a href="#home-screen-widget"><img src="https://img.shields.io/badge/Widget-4_sizes-BD3975" alt="Widget · 4 sizes"></a>
  <a href="#accounts-and-sync"><img src="https://img.shields.io/badge/Sync-Supabase-087B65?logo=supabase&amp;logoColor=white" alt="Sync with Supabase"></a>
</p>

<p align="center">
  <strong>English</strong> &nbsp;|&nbsp; <a href="README.pl.md">Polski</a>
</p>

<p align="center">
  Hold the flame for five seconds to log a day.<br>
  Track daily habits offline or sign in with email to sync across devices.
</p>

<p align="center">
  <a href="#quick-start">Quick start</a> ·
  <a href="#accounts-and-sync">Accounts and sync</a> ·
  <a href="#home-screen-widget">Home screen widget</a> ·
  <a href="#haptics">Haptics</a> ·
  <a href="#build-from-source">Build from source</a> ·
  <a href="#tests">Tests</a>
</p>

## Quick start

Each habit has its own flame, streak count, personal best, and calendar.

1. Swipe up or tap the arrow on the welcome screen. Choose **Continue as a guest** to keep your data on this device, or **Sign in with email** to sync across devices.
2. To start a new streak, enter a name or pick a suggestion, then tap **Create streak**. If you already have guest streaks, you can [copy them to your account](#accounts-and-sync).
3. On **Home**, hold the gray flame until the bar fills. The flame turns orange from the bottom up. Once the bar is full, lift your finger. The flame jumps and the counter updates when it lands.
4. Tap the calendar or a date at the top of **Home** to see your history. Open **Streaks** and tap `+` to add another habit or `…` to edit one.

**Try it without logging a day.** Open **Settings → Haptics → Flame preview**. A full hold takes the preview from day 1 to day 2. Tap **Try again** to reset it. The preview works with haptics off and never changes your local or synced history.

### Gestures and daily counts

- **Cancel a hold.** Lift your finger early, slide off the flame, touch the screen with a second finger, or switch apps. Vibration stops immediately. The flame and bar rewind, and you can start a fresh five-second hold right away.
- **Switch tabs.** Tap or drag along the bottom bar, or swipe sideways across the page. On **Home**, start the swipe outside the flame. Holding the calendar temporarily locks tab switching while the flame and sparks keep moving.
- **Log once a day.** Each habit follows the phone’s local date. At midnight the flame turns gray and yesterday’s count stays visible. Miss a full day and **Home** shows **No streak**. Your history and personal best stay intact.

### Language

Go to **Settings → App language** and choose **System default**, **Polski**, or **English**. Streakker follows the phone’s language by default and falls back to English. On Android 13 and later, you can also use [Android’s per-app language settings](https://developer.android.com/guide/topics/resources/app-languages).

The choice applies to this device, including the calendar, sign-in messages, and screen reader descriptions for the app and widget. Streak names stay exactly as you entered them.

Sign-in emails always use the subject `Your Streakker sign-in code` and the [English template](supabase/templates/code.en.html), both for new accounts and for returning users. A [Polish template](supabase/templates/code.pl.html) is available if you run your own Supabase project.

## Accounts and sync

**Guest mode** works offline and keeps your history on the device. To keep it when updating, install the new APK over the existing app. Uninstalling Streakker or clearing its storage removes guest history and any changes that have yet to sync.

**Signing in** opens a separate history. Go to **Settings → Guest mode → Sign in with email**, enter your address, and use the one-time code from your inbox. Streakker checks the account before asking you to create a streak.

| What you see | What to do |
| --- | --- |
| An empty account and existing guest streaks | Check the email address and the preview, then tap **Save to account** to copy every guest streak and its history. |
| An empty account you want to keep separate | Choose **Start a new streak**. The back arrow returns to guest mode without copying anything. |
| Streaks already on the account | Streakker opens them automatically. If there are guest changes to import, use **Settings → Account → Copy guest streaks** and confirm with **Copy streaks**. Streakker combines completed dates for matching names. |

Copying leaves the originals in guest mode. Changes to the account and to the guest copies are independent. The active streak, motion preferences, and haptic settings stay on this device.

**Upgrading from 1.6.** If the app asked you to name a first streak after signing in, install the update over the existing app and reopen it while online. An active session lets you continue without another code. If you already created a streak, use **Copy guest streaks** in account settings.

### When changes sync

Streakker saves locally right away. While signed in, it syncs names and completed dates after edits, when you return to the app, when the connection comes back, and once a minute while the app is open. In **Settings → Account** you can check the status, tap **Sync now**, or **Sign out** on this device.

Supabase uses row-level security to keep accounts separate. Each write checks the previous revision. If two devices edit the same history, Streakker combines completed dates and respects deletions. If both rename the same streak, the name already saved on the server wins.

Streakker encrypts session tokens with a key from Android Keystore. It keeps the email code in memory only during sign-in.

## Home screen widget

On ColorOS, resizing the app icon changes the size of the flame. To see the day count, add the [Android widget](https://developer.android.com/develop/ui/views/appwidgets/layouts).

1. Open **Settings → Streak widget**, or long-press the app icon and choose **Add streak counter**. Some launchers shorten the shortcut to **Add counter**.
2. Choose **Monochrome** for a light background or turn it off for an orange flame on a dark background. Tap **Add to home screen** and confirm. You can also use **Widgets → Streakker → Streak widget** on your home screen.
3. Long-press the widget and drag an edge or corner. The available sizes and handles depend on your launcher.

| Size | Layout |
| --- | --- |
| 1 × 1 | Flame only |
| 2 × 1 | Counter beside the flame |
| 1 × 2 | Counter below the flame |
| 2 × 2 | Larger flame with the counter below |

Tap the widget to open **Home**. It follows the last streak selected on this device and hides the habit name and account address. Signing out clears the count.

The widget updates when you change streaks, log a day, sync, or change the date or time zone. The overnight refresh can wait until the phone wakes up.

## Haptics

Open **Settings → Haptics**. Choose **Light**, **Medium**, or **Strong**, then open **Haptic style** to compare **Tab**, **Save**, and **Ignite** with the same settings.

| Style | What it feels like |
| --- | --- |
| System | Your phone chooses the feedback for buttons and tabs. On supported devices you can still adjust the flame’s strength. |
| Crisp | One short, sharp click |
| Bouncy | A tap with a lighter rebound |
| Soft | A gradual rise and fade |
| Deep | A low, heavy beat |
| Pulsing | Two beats like a heartbeat |

Tap **Flame haptics** for a short sample or **Flame preview** for the full five-second gesture. From the preview, press **Back** once to return to haptics and once more to return to settings.

Turn off **Interface haptics** to keep feedback for the flame and samples only. Turn off **In-app haptics** to silence all vibration in Streakker.

### How the flame feels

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

## Build from source

The [Streakker 1.8 APK](https://github.com/s1rd0/Streakker/releases/download/v1.8/Streakker-1.8.apk) includes email sign-in. The [release notes](https://github.com/s1rd0/Streakker/releases/tag/v1.8) include its SHA-256 checksum. A fresh checkout builds in guest mode by default. To enable sync in your own build, [configure Supabase](#configure-your-own-supabase-project) before compiling.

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

When adding interface text, update both the [English resources](app/src/main/res/values/strings.xml) and the [Polish resources](app/src/main/res/values-pl/strings.xml).

## Configure your own Supabase project

Skip this section if you use the published APK or only need guest mode.

1. Apply the [sync migration](supabase/migrations/20261226123500_streakker_sync.sql) to a new Supabase project. The hosted Streakker project has used this migration since version 1.1.
2. Enable email sign-in, new account registration, and email confirmation. In **Authentication → Emails → SMTP Settings**, connect a [custom SMTP provider](https://supabase.com/docs/guides/auth/auth-smtp). New projects on the Free plan [need custom SMTP to edit email templates](https://supabase.com/changelog/46599-changes-to-email-template-customisation-on-free-tier).
3. In **Authentication → Emails → Templates**, update both **Confirm signup** and **Magic link or OTP**. Set the subject to `Your Streakker sign-in code` and paste the [English HTML](supabase/templates/code.en.html) into each template. Keep the `{{ .Token }}` placeholder so the email contains a [one-time code](https://supabase.com/docs/guides/auth/auth-email-passwordless).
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

- **UI tests** use isolated test data. They cover widget resizing, profile counters, calendar gestures, tab switching, streak editing, haptic settings, and the flame preview. They also check color fill in both motion modes, early release, and duplicate check-ins.
- **[First sign-in tests](app/src/androidTest/java/pl/streakker/app/FirstHabitTest.kt)** cover naming a first streak, restoring a session with guest history, copying data only after confirmation, reconnecting after an interruption, and concurrent edits on another device. Sign-in tests also cover returning from the email app and entering an existing code. HTTP tests use a local server and send no email.
- **[Database isolation tests](supabase/tests/isolation.sql)** check permissions and revision handling in a transaction that rolls back at the end.

## Typeface

Streakker includes Plus Jakarta Sans under the [SIL Open Font License 1.1](app/src/main/assets/PlusJakartaSans-OFL.txt).
