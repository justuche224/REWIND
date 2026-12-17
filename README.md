# Rewind

Rewind is an Android app that keeps a private copy of your chat notifications, so messages people delete or edit stay readable. It works with WhatsApp, WhatsApp Business, Telegram, Instagram, Messenger, Messages and X. Everything stays on the phone: no accounts, no cloud.

Package `com.zynkart.rewind` · Android 7 (API 24) and newer · Kotlin, Jetpack Compose, Room.

## Optional disguise

Rewind can disguise itself as a puzzle game called Puzzles (2048 and Minesweeper). It is off by default and is turned on in Settings. While it is on, the launcher shows Puzzles, and a secret code you choose is the only way into Rewind. Android's own system screens and notifications call the app "Replay" for everyone.

Install page for users: https://labs.zynkart.app/rewind/

## Build and run

You need Android Studio (its bundled JDK is used when `JAVA_HOME` isn't set) and a phone with USB debugging.

```
./gradlew installDirectDebug   # build and install a debug build on the connected phone
./gradlew testDirectDebugUnitTest
```

There are two product flavors:

| Flavor | For | Difference |
|---|---|---|
| `direct` | F-Droid and direct installs | Can open Android's one-tap "ignore battery optimizations" dialog |
| `play` | Google Play | Sends people to battery settings instead, as Play policy requires |

Debug builds are signed with `debug.keystore` in the project root (not committed). An optional `.env` (copy `.env.example`) is read at build time; nothing in it is required today.

## Release and distribution

- `scripts/release.sh apk` builds the signed `direct` release APK; `scripts/release.sh bundle` builds the `play` release bundle for Google Play.
- `scripts/publish-fdroid.sh` publishes a new version to the Zynkart Labs F-Droid repo and site; `--site-only` redeploys just the web pages.

Everything about releasing, hosting, signing keys and backups is in [docs/distribution.md](docs/distribution.md).

## Project layout

| Path | What's there |
|---|---|
| `app/src/main/java/com/zynkart/rewind/` | App code: `service/` (notification listener), `data/` (Room), `worker/`, `security/`, `ui/` |
| `distribution/` | F-Droid repo config, Rewind's store listing, the labs.zynkart.app pages and their Cloudflare config |
| `scripts/` | Release and publish scripts |
| `doc/AUDIT.md` | Codebase audit and roadmap |
| `docs/superpowers/` | Design specs and implementation plans |
