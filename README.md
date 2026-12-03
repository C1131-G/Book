# Cnot

Cnot is a private Android notebook for quick notes, daily pages, groups, tags, photos, topics and connected ideas. It uses the same Supabase project and sign-in account as Crou, Crem and Cmon, with separate Cnot tables and private photo storage.

## Use

Sign in with your existing account. Add a note or open today's page, type a title and content, and optionally add a group, comma-separated tags, and photos. The editor's formatting buttons apply to selected text; select text before adding a link. Choose a date to open another daily page. Notes and photos are saved on the phone first; Settings shows pending sync work. On a new phone, sign in and allow sync to restore notes and photos. Leave the app open until photos have downloaded if you need them offline.

Create a topic under Explore to give an idea its own page inside a group. In a note or topic, use **Connect to…** to choose another note, daily page or topic. Connections appear on both pages; tap one to open it. **Your graph** shows connected items as points and lines: pinch to zoom, drag to pan, or use the accessible list below the graph. **Search** finds note text, titles, tags, groups and topic descriptions, with type and group filters.

Cnot queues network-constrained background sync and retries when offline. Signing out waits for local changes to sync. If a cloud note has changed since this phone last synced it, Cnot retains the cloud version and saves the local version as a separate `Recovered:` note. Device biometrics or screen lock protect an existing session on reopen, as in Crou.

## Shared Supabase project

The existing project and account are shared. `cnot_notes`, `cnot_photos`, `cnot_topics` and `cnot_connections` are separate from other apps' tables. Images live in the private `cnot-photos` bucket, under the signed-in user's ID. Row-level security protects records and photo objects. Cnot uses the Phase 1 and Phase 2 migrations in `supabase/migrations`; the directory also contains the existing shared-project migration history. Do not reset the shared project. If maintaining another app's Supabase migration history, include the Cnot migration before applying later migrations so its history remains complete.

Set `CNOT_SUPABASE_URL` and `CNOT_SUPABASE_PUBLISHABLE_KEY` to the same project URL and publishable key used by Crou. A publishable key is public client configuration; never use a service-role key. The same names are GitHub Actions repository variables.

## Build and release

Install JDK 17 and Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` or create `local.properties` for your Android SDK. Run:

```sh
./gradlew :app:ktlintCheck :app:lint :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

GitHub Actions runs checks and Android emulator storage tests. A successful push to `main` builds and verifies a signed APK, uploads it as `cnot-signed-release-apk`, and publishes a versioned GitHub release. Settings checks for newer releases. Increment both `versionCode` and `versionName` before a later release. The signing key is stored at `C:\Users\Administrator\.cnot-signing\cnot-release.jks`; the password is in `password.dpapi` alongside it, protected by this Windows account. Back up the key and password securely; losing the key prevents future updates from installing over the existing app. GitHub stores signing material as encrypted repository secrets.

Books, full backup/import, and trash are later phases. The graph and search will include books when the bookshelf is added.
