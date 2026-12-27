# Contributing to Medicine Reminder

Thanks for helping. This is a one-person project maintained in spare time: every contribution is reviewed, not every one can be accepted, and replies may take a while.

## Ways to help

- **Report a bug or suggest a feature:** [open an issue](https://github.com/bijay085/medicine-reminder/issues/new/choose). Remove medicine names and other health details from screenshots and backup files first.
- **Test on your phone:** say which model and Android version you used, and whether reminders arrived on time, also after a restart and with the screen off.
- **Change the code:** open a pull request.
- **Report a security problem:** see [SECURITY.md](SECURITY.md), not a public issue.

## Scope

This is a small, local-only reminder app. It will not give medical advice, guess a dose from a medicine name, or add accounts, cloud sync, ads or analytics. Discuss new features, permissions and dependencies in an issue before writing code.

## Build

See [Build from source](README.md#build-from-source). Keep scheduling logic in `Schedule.kt`, free of Android classes, and add a test in `ScheduleTest.kt` when you change it.

## Pull requests

1. Fork the repository and branch from `master`.
2. Keep each pull request to one fix or feature and follow the existing style.
3. Run `./gradlew :app:testDebugUnitTest :app:assembleRelease`.
4. Say what you tested on a phone or emulator and what you did not.
5. Do not change `versionCode` or `versionName`; the maintainer handles releases.

## License

By contributing you agree that your contribution is shared under the [MIT License](LICENSE).
