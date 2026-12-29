[Streakker](../README.md) · **English** | [Polski](guide.pl.md)

# User guide

## Quick start

1. Swipe up on the welcome screen. Choose **Continue as a guest** or **Sign in with email**.
2. Name your habit or pick a suggestion, then tap **Create streak**.
3. On **Home**, hold the gray flame for **5 seconds**. When the bar fills, you can lift your finger. The flame turns orange and your count goes up when it lands.

Let go early or slide off the flame to cancel. To try the gesture without logging a day, open **Settings → Haptics → Flame preview**.

- **History** — Tap the calendar or a date on **Home**. Each habit has its own calendar and personal best.
- **More habits** — Open **Streaks**. Tap `+` to add a habit or `…` to edit one.
- **Language** — In **Settings → App language**, choose **System default**, **English** or **Polski**. Sign-in emails are always in English.

### How days count

You can log each habit once per day. At local midnight the flame turns gray. Your streak stays active until the end of the new day. If you miss a full day, the streak ends, but your calendar and personal best stay intact.

## Achievements

Tap the trophy on **Home** to see your badges and progress toward the next one. Each habit has 12 badges, from 3 to 2,000 days in a row. Past streaks count, and you keep earned badges even if you miss a day.

- **100 days** earn bronze laurels around the counter. They turn silver at **365 days**.
- At **1,000 days**, a golden phoenix rises from the flame and fills the screen with a single beat of its wings. The flame, counter, laurels and completed dates turn gold.
- **2,000 days** bring a rainbow crown in place of the trophy. The gold accents turn rainbow. The widget follows the same colors unless **Monochrome** is on.

When your next check-in unlocks a badge, the screen begins to shake gently as you hold the flame. The movement builds over five seconds. **Reduce motion** turns off the shake and badge animations, including the phoenix’s brief white flash.

## Accounts and sync

**Guest mode** saves your history on this device. Install updates over the existing app. Uninstalling or clearing app storage erases guest history and any unsynced changes.

To sync across devices, open **Settings → Guest mode → Sign in with email**. Enter the one-time code from your inbox.

- **New account** — Check your email address and the preview, then tap **Save to account** to copy your guest streaks. Choose **Start a new streak** to keep them separate.
- **Existing account** — Your synced streaks open automatically. To import guest data, use **Settings → Account → Copy guest streaks** and confirm with **Copy streaks**.

Streakker combines completed dates for matching names. The original guest streaks remain on the device and can be edited separately.

Open **Settings → Account** to check the sync status, select **Sync now** or sign out. The selected habit, motion preferences and haptic settings stay on this device.

## Daily reminders

Reminders are off by default. In **Settings → Reminders**, allow notifications and tap **Time**. Scroll the hours and minutes or choose **Type a time**, then tap **Save**.

Streakker checks this phone’s records and sends at most one reminder a day if any habits are still open. It works offline and in guest mode. Changes from another device count after syncing. Android may delay delivery to save power.

## App updates

Open **Settings → Updates** to choose how often you get new builds.

| Channel | What you get |
| --- | --- |
| **Stable** (default) | Alpha and Beta releases after full testing. |
| **Nightly** | Smaller batches after basic tests, plus Stable releases. |
| **Master** | Every tested app update, including Nightly and Stable. |

Streakker checks GitHub about every 12 hours when online. Android may delay the check. Turn off **Update notifications** to mute new versions without affecting habit reminders. Turn off **Background checks** to use **Check now** only.

Tap a notification to read the release notes. To install, choose **Download APK** and open the downloaded file. Switching channels keeps your installed version and habits. If you switch back to Stable, wait for a newer Stable build.

## Home screen widget

The app icon and widget follow the habit selected on **Home**. An outline means it’s still due today. A filled flame means you’ve logged it. When a new day starts, the outline returns and the counter keeps your streak.

1. Open **Settings → Streak widget**, or long-press the app icon and choose **Add streak counter**.
2. Pick a color scheme, tap **Add to home screen** and confirm. You can also add it through **Widgets → Streakker → Streak widget** on your home screen.
3. Long-press the widget and drag a corner or edge. Available sizes depend on the launcher.

| Size | Layout |
| --- | --- |
| 1 × 1 | Flame only |
| 2 × 1 | Counter beside the flame |
| 1 × 2 | Counter below the flame |
| 2 × 2 | Larger flame with the counter below |

On ColorOS, resizing the app icon only changes the flame’s size. Use the widget to see the count.

The widget hides the habit name. Tap it to open **Home**. Signing out clears the count. Overnight updates may wait until the phone wakes up.

## Haptics

Open **Settings → Haptics**. Choose a strength, then open **Haptic style** to compare samples for tabs, saving and ignition.

| Style | What it feels like |
| --- | --- |
| System | Your phone chooses the feedback for buttons and tabs. On supported devices you can still adjust the flame’s strength. |
| Crisp | One short, sharp click |
| Bouncy | A tap with a lighter rebound |
| Soft | A gradual rise and fade |
| Deep | A low, heavy beat |
| Pulsing | Two beats like a heartbeat |

- **Flame preview** lets you try the full gesture from day 1 to day 2. Tap **Try again** to reset it. Your history stays unchanged.
- **Interface haptics** controls feedback for buttons and tabs. Turn off **In-app haptics** to silence all vibration.
- **Settings → Reduce motion** turns off sparks, swaying, jumps and tab animations. The flame still fills with color.

[Build and test Streakker](development.md) · [How the flame and vibration work](development.md#flame-and-vibration)
