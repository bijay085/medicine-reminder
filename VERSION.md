# Version history

The latest release is listed first.

## Release rules

- Versions use `MAJOR.MINOR`. Every release increases MINOR; a breaking release increases MAJOR.
- To release: raise `versionCode` and `versionName` in `app/build.gradle.kts`, add the matching entry here, and push both to `master` in one commit.
- GitHub Actions then creates the `vX.Y` tag, the release and the signed APK. Do not create them by hand.
- Never reuse a version number or replace a published APK.

### Template for a new version

Always use `X.Y` here, never a real version number: release notes are found by matching the heading.

```markdown
## [X.Y] - YYYY-MM-DD

### Newly Added
- ...

### Fixes
- ...
```

---

## [1.2] - 2026-12-27

### Newly Added
- None.

### Fixes
- The screens look like the earlier app again: its fonts, colours, buttons, cards, switches, dialogs, timeline and bottom bar.
- Each reminder shows as its own notification, as before.
- Typing in a time box replaces the old digits.

## [1.1] - 2026-12-27

### Newly Added
- Medicine Reminder is now a native Android app.
- Reminders are set up to a week ahead and restored after a restart, without opening the app each day.
- Uninstall the earlier version before installing this one. Export a backup first, then import it here.

### Fixes
- Changing meal times, or disabling or deleting a medicine, now moves or removes its pending reminders.
