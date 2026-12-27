# Medicine Reminder

A native Android (Kotlin, Jetpack Compose) app for keeping a simple local medicine schedule. It records the user's medicines and timing instructions, builds a daily timeline around meal times or fixed times, and schedules local device reminders.

This repository contains an active v1 implementation. It is not a medical advice, diagnosis, dosage, or prescribing tool. Users must enter and verify the medicine, amount, and schedule themselves.

## Install

Download the APK from the [latest release](https://github.com/bijay085/medicine-reminder/releases/latest), open it on your phone and allow installing from that source. It needs Android 7.0 or newer. Each release has a `.sha256` file to check the download.

If you have the earlier React Native version, export a backup, uninstall it, install this one and import the backup.

## Current features

- Today's timeline with meal events and medicine doses.
- Medicine add, edit, enable/disable, and delete flows.
- Multiple daily reminder times per medicine.
- Meal-relative schedules before or after breakfast, lunch, or dinner.
- Fixed-time schedules.
- Configurable default breakfast, lunch, and dinner times.
- Today-only meal-time overrides that move linked doses without changing the permanent default.
- Dose states for pending, taken, delayed, and missed display states.
- Configurable delay duration for dose actions (`+5`, `+10`, `+15`, or `+30` minutes).
- Local Android notifications for doses, alarms, hydration, sleep, and test reminders.
- One-off and weekly alarms for appointments or other time-based reminders.
- Dose history for doses marked taken or delayed.
- Local JSON backup export and import.
- Optional AI-assisted medicine-form filling using a copied prompt and pasted JSON. No AI service or API key is bundled with the app.
- Short local sound files for notification and in-app feedback.

## Product boundaries

The app stores data on the device. There is no account, backend, cloud database, cloud sync, advertising, or analytics service in this project.

The app does not infer dosage from a medicine name and does not provide medical instructions for missed doses. Notification delivery depends on Android notification permission and device background/battery settings.

## Build from source

You need the Android SDK (API 37) and Java 17 or newer. Open the project in Android Studio, or run:

```bash
./gradlew :app:testDebugUnitTest   # logic tests
./gradlew :app:assembleRelease       # unsigned release APK
```

## Releases

Pushing a version bump in `app/build.gradle.kts` to `master` creates the tag, the GitHub release and the signed APK. See [`VERSION.md`](./VERSION.md).

One-time setup, before the first release: run [`tools/setup-signing.ps1`](./tools/setup-signing.ps1). It creates the app's signing key outside the repository and stores it in the four `MEDREMINDER_*` Actions secrets.

The application ID is `com.medicinereminder.app`. The native app is signed with a new key, so an older install must be removed first (export a backup, then import it).

## Permissions

| Permission | Why |
|---|---|
| Notifications | To show reminders. |
| Exact alarms | To fire reminders at the set time. |
| Run at startup | To restore reminders after a restart. |
| Vibrate | For reminder notifications. |

The app has no internet permission.

## Project layout

All code is in `app/src/main/java/com/medicinereminder/app/`:

| File | Contents |
|---|---|
| `Data.kt` | Saved data and the backup format |
| `Schedule.kt` | Timeline and reminder calculations |
| `Reminders.kt` | Alarms and notifications |
| `*Screen.kt`, `Ui.kt`, `MainActivity.kt` | Screens and shared controls |

## Notification notes

- Android notification permission is requested when a reminder is first needed.
- Dose reminders have a follow-up 15 minutes later unless the dose is marked taken or delayed.
- One alarm is set for the next due reminder; it is recalculated after every change, after each reminder, and after a restart or clock change.
- The bundled sound files in `app/src/main/res/raw/` are silent placeholders. Replace them, keeping the names, to hear sounds. Android keeps a channel's first sound, so reinstall after replacing `notification.wav`.

## Data and backups

App data is stored on the device. Settings can export a JSON backup and import it later; backups from the earlier React Native app import too.

## Contributing

See [CONTRIBUTING.md](./CONTRIBUTING.md) and the [Code of Conduct](./CODE_OF_CONDUCT.md). Report security problems as described in [SECURITY.md](./SECURITY.md). Release history is in [VERSION.md](./VERSION.md).

## License

[MIT](./LICENSE). The bundled Space Grotesk and Plus Jakarta Sans fonts are under the SIL Open Font License; see [`licenses/`](./licenses/).
