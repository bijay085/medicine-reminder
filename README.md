# Medicine Reminder

A native Android (Kotlin, Jetpack Compose) app for keeping a simple local medicine schedule. It records the user's medicines and timing instructions, builds a daily timeline around meal times or fixed times, and schedules local device reminders.

This repository contains an active v1 implementation. It is not a medical advice, diagnosis, dosage, or prescribing tool. Users must enter and verify the medicine, amount, and schedule themselves.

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

## Build

Open the project in Android Studio, or with the Android SDK and Java 17+ available:

```bash
./gradlew :app:testReleaseUnitTest   # logic tests
./gradlew :app:assembleRelease       # unsigned release APK
```

## Releases

Pushing a version bump in `app/build.gradle.kts` to `master` creates the tag, the GitHub release and the signed APK. See [`VERSION.md`](./VERSION.md).

One-time setup, before the first release: run [`tools/setup-signing.ps1`](./tools/setup-signing.ps1). It creates the app's signing key outside the repository and stores it in the four `MEDREMINDER_*` Actions secrets.

The application ID is `com.medicinereminder.app`. The native app is signed with a new key, so an older install must be removed first (export a backup, then import it).

## Notification notes

- Android notification permission is requested when a reminder is first needed.
- Dose reminders have a follow-up 15 minutes later unless the dose is marked taken or delayed.
- One alarm is set for the next due reminder; it is recalculated after every change, after each reminder, and after a restart or clock change.
- The bundled sound files in `app/src/main/res/raw/` are silent placeholders. Replace them, keeping the names, to hear sounds. Android keeps a channel's first sound, so reinstall after replacing `notification.wav`.

## Data and backups

App data is stored on the device. Settings can export a JSON backup and import it later; backups from the earlier React Native app import too.

## License

See [`LICENSE`](./LICENSE).
