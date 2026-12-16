# Distributing Rewind

How Rewind gets to people, how to release a new version, and what to back up.

## Why F-Droid

Sending people the APK file doesn't work. When they open it from a browser, chat app or file manager, Android shows "App not installed". The cause is Google Play Protect's enhanced fraud protection: it blocks apps installed from those sources when they use sensitive permissions, and Rewind needs notification access. There's no override for the user. (Installs over USB with `adb` aren't affected, which is why it works on a developer's phone.)

Installs through an app store get through. So until Rewind is on Google Play, people install it with [F-Droid](https://f-droid.org), a free app store, from our own source:

- **Zynkart Labs source (repo):** https://labs.zynkart.app/fdroid/repo
- **Install page to share:** https://labs.zynkart.app/rewind/
- **Apps page:** https://labs.zynkart.app

We use the official F-Droid app and host only our own repo. A rebranded store app would be a new unknown installer, which Play Protect distrusts. Our repo doesn't need to be open source; only F-Droid's main catalog does.

## What users go through

Tested on a Samsung phone (2026-12-16) from a clean state:

1. **Get F-Droid.** Download from the install page, open the file, Install. Chrome asks "Download from this site?". If the browser has never installed an app, Android asks once to allow it.
2. **Add the source.** "Add to F-Droid" on the install page opens F-Droid straight to "Zynkart Labs" (it's a `fdroidrepos://` link carrying the repo fingerprint). They tap Add repository. On a computer the page shows a QR code instead.
3. **Install Rewind.** The first time, Android asks to let F-Droid install apps; after turning it on, they go back and tap Install again. For a build Play Protect hasn't seen, it shows "App scan recommended": Scan app → "This app looks safe" → Install. This prompt can come back for each new release.

Updates arrive through F-Droid after that.

## Releasing a new version

Run from the project root on an up-to-date `main`.

1. In `app/build.gradle.kts`, raise `versionCode` (F-Droid only offers higher ones) and set `versionName`.
2. Write the "what's new" note in `distribution/fdroid/metadata/com.zynkart.rewind/en-US/changelogs/<versionCode>.txt`.
3. Run `scripts/publish-fdroid.sh`. It builds the signed `direct` release, adds it to the repo, signs the repo index and deploys the site.
4. Commit the version bump and changelog.

The script refuses to replace an already published versionCode with a different APK, so a forgotten bump fails safely.

Other modes:

| Command | Does |
|---|---|
| `scripts/publish-fdroid.sh --site-only` | Redeploys the web pages only. Reuses the signed repo on this Mac, and refuses if it isn't there (a deploy replaces every file, so it would take the repo offline). |
| `scripts/publish-fdroid.sh --no-build` | Publishes the release APK already in `app/build/` without rebuilding. |
| `--dry-run` (with any of the above) | Builds everything into `distribution/dist/` without deploying. |

### Editing the listing and pages

| What | Where |
|---|---|
| Rewind's F-Droid summary, description, icon | `distribution/fdroid/metadata/com.zynkart.rewind/en-US/` |
| Category, author, website | `distribution/fdroid/metadata/com.zynkart.rewind.yml` |
| Repo name, description, icon | `distribution/fdroid/config.yml`, `distribution/fdroid/repo-icon.png` |
| labs.zynkart.app home page | `distribution/site/index.html` |
| Rewind install page | `distribution/site/rewind/index.html` (`__FINGERPRINT__` is filled in by the script) |

## Hosting

The site and repo are a Cloudflare Worker named `zynkart-labs`, serving static files, on the custom domain `labs.zynkart.app`. It lives in the Cloudflare account that owns the `zynkart.app` zone. Config: `distribution/wrangler.jsonc`.

- **Why a Worker, not Pages:** Cloudflare has folded Pages into Workers, and its Pages deploy command no longer works on its own. A static-assets Worker is the replacement, also free, and Wrangler can attach the custom domain and create its DNS record itself.
- **Why `worker.js` exists:** F-Droid names icon files like `icon_<base64>=.png`. Cloudflare redirects paths containing `=` to `%3D`, and F-Droid doesn't follow that redirect, so app icons showed as placeholders. The Worker serves `/fdroid/*` directly; everything else is plain static files.
- **DNS:** `zynkart.app` has a wildcard record pointing at the main Zynkart server. `labs` has its own record, created by Wrangler, that points at the Worker. Every other subdomain is unaffected.
- `distribution/site/_headers` makes F-Droid's index files always revalidate.

## Signing keys and backups

Two keys matter. Back up the file **and** its password for each, somewhere other than this Mac.

| Key | File | Password (macOS Keychain service) | Alias | If lost |
|---|---|---|---|---|
| App signing key | `~/keys/rewind-upload.jks` | `rewind-upload-keystore` (store and key password are the same) | `upload` | You can't release updates; users would have to uninstall and lose their data to get a new build. |
| F-Droid repo key | `~/keys/zynkart-fdroid-repo.jks` | `zynkart-fdroid-repo` (store and key password are the same) | `zynkart-labs` | The repo fingerprint changes: every user must remove and re-add the source, and the install page's link stops matching. |

- **Repo fingerprint (public):** `8849368F96DF6FD630A55388B8393EFAA1C746E7D2D5610BEB4B0DC9B9738EC6`. A restored repo key must produce this same fingerprint.
- **Show a password** in Terminal (not in shared logs or chats): `security find-generic-password -s <service> -w`.
- **Never commit** `*.jks`, `*.keystore` or `.env`. `.gitignore` covers them.
- **No backup needed:** the generated repo (`distribution/fdroid/repo/`) and site (`distribution/dist/`) are rebuilt by the script. `debug.keystore` only signs test builds; losing it means reinstalling once on a test phone.

## Setting up a new computer

1. Android Studio with the Android SDK (`~/Library/Android/sdk`).
2. Restore both keys to `~/keys/` and add their passwords to Keychain:
   ```
   security add-generic-password -s rewind-upload-keystore -a "$USER" -w
   security add-generic-password -s zynkart-fdroid-repo -a "$USER" -w
   ```
   (`-w` with no value prompts for the password, so it stays out of shell history.)
3. Install the F-Droid server tools into `~/.venvs/fdroidserver`, using prebuilt packages so nothing gets compiled from source:
   ```
   python3 -m venv ~/.venvs/fdroidserver
   ~/.venvs/fdroidserver/bin/pip install --prefer-binary \
     --only-binary bcrypt,cryptography,pynacl,pillow,lxml,numpy,ruamel.yaml.clib,pyyaml,cffi,pycairo,psutil \
     fdroidserver
   ```
   Use a Python that has prebuilt wheels for those packages (3.14 worked; 3.15 didn't at the time). Avoid `brew install fdroidserver`, which compiles a long chain of media libraries.
4. Log Wrangler in to the Cloudflare account that owns `zynkart.app`: `npx wrangler@4.173.1 login`. The script pins this Wrangler version (`WRANGLER_VERSION` overrides it).
5. The signed repo isn't in git, so run a full `scripts/publish-fdroid.sh` once before using `--site-only`. Only the current APK gets republished; that's fine, F-Droid offers just the latest.

## Google Play

The `play` flavor is ready: `scripts/release.sh bundle` builds `app/build/outputs/bundle/playRelease/app-play-release.aab`.

- **Play App Signing:** when setting it up, choose to **use your own key** (`rewind-upload.jks`), not a Google-generated one. With the same key on both channels, people can move from the F-Droid install to the Play install and keep their data.
- Use the same `versionCode` sequence for both channels.
- Play also needs a notification-access disclosure and a privacy policy before review.

## Open items

- Check the F-Droid description's claim that messages in an open or muted chat aren't captured (`description.txt`).
- An unused `zynkart-labs` Worker from a first deploy attempt sits in a second Cloudflare account; it serves nothing and can be deleted from that account's dashboard.
