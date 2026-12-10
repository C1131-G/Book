# Cnot

Cnot is a private Android notebook for quick notes, daily pages, books, groups, tags, photos, topics and connected ideas. It uses the same Supabase project and sign-in account as Crou, Crem and Cmon, with separate Cnot tables and private photo storage.

## Use

Sign in with your existing account. Tap **+** to add a note, or open today's page from the **Notes** tab, then type a title and content, and optionally add a group, comma-separated tags, and photos. The editor's formatting buttons apply to selected text; select text before adding a link. Pick another day in the week strip, or tap the month to choose a date, to open its daily page. Notes and photos are saved on the phone first; Settings shows pending sync work. On a new phone, sign in and allow sync to restore notes and photos. Leave the app open until photos have downloaded if you need them offline.

Add a topic under **Topics** to give an idea its own page inside a group. In a note or topic, use **Connect to…** to choose another note, daily page or topic. Connections appear on both pages; tap one to open it. **Your graph** shows connected items as points and lines: pinch to zoom, drag to pan, or use the accessible list below the graph. **Search** finds note text, titles, tags, groups and topic descriptions, with type and group filters.

Use the **Books** tab to add books, mark them owned or wanted, and track reading status separately. Add chapters and notes, log dated reading sessions, and save a rating, review, and optional cover. Daily pages show notes created and reading sessions logged for that date. Books can be connected to notes and topics, viewed in the graph, and found by book or chapter text in Search. For notes created before this update, the available last-edited date is used as an approximate creation date.

In Settings, **Trash** holds deleted notes, topics and books for 30 days; restore an item to recover its attachments and connections. Permanent deletion removes the item's Cnot records and images. Expired or permanently deleted items are removed when Cnot next syncs; leave the app signed in and connected so queued deletion can finish. Opening a trashed daily page restores it.

In Settings, use **Export all data** to create a private ZIP containing Cnot notes, formatting, photos, books, chapters, reading history, topics, connections and covers, including items still in trash. Sync first so all images are downloaded. **Import data** validates the archive and adds copies without replacing existing data. If the same daily date already exists, the imported copy becomes a regular note. The backup file is not encrypted, so store it somewhere private. Import supports up to 512 MB total and 10 MB per image.

Settings also has **Delete all Cnot data**. It syncs first, then queues permanent removal of Cnot data and files from this phone and the shared cloud project. Your login account and the other apps' data are not deleted. Export a backup first if needed, and remain signed in until sync finishes.

Cnot queues network-constrained background sync and retries when offline. Signing out waits for local changes to sync. If a cloud note has changed since this phone last synced it, Cnot retains the cloud version and saves the local version as a separate `Recovered:` note. Cnot asks for your fingerprint or screen lock once every 72 hours and opens without a lock in between.

## Shared Supabase project

The existing project and account are shared. `cnot_notes`, `cnot_photos`, `cnot_topics`, `cnot_connections`, `cnot_books`, `cnot_chapters`, `cnot_reading_sessions` and `cnot_book_covers` are separate from other apps' tables. Images live in the private `cnot-photos` bucket, under the signed-in user's ID. Row-level security protects records and photo objects. Cnot uses the Phase 1 through Phase 4 migrations in `supabase/migrations`; the directory also contains the existing shared-project migration history. Do not reset the shared project. If maintaining another app's Supabase migration history, include the Cnot migration before applying later migrations so its history remains complete.

Set `CNOT_SUPABASE_URL` and `CNOT_SUPABASE_PUBLISHABLE_KEY` to the same project URL and publishable key used by Crou. A publishable key is public client configuration; never use a service-role key. The same names are GitHub Actions repository variables.

## Build and release

Install JDK 17 and Android SDK Platform 36 and Build Tools 35.0.0. Set `ANDROID_HOME` or create `local.properties` for your Android SDK. Run:

```sh
./gradlew :app:ktlintCheck :app:lint :app:testDebugUnitTest :app:assembleDebug :app:assembleDebugAndroidTest
```

Enable the pre-push Kotlin format check once per clone with `git config core.hooksPath .githooks`.

GitHub Actions runs checks and Android emulator storage tests. A successful push to `main` builds and verifies a signed APK, uploads it as `cnot-signed-release-apk`, and publishes a versioned GitHub release. Settings checks for newer releases. Increment both `versionCode` and `versionName` before a later release. The signing key is stored at `C:\Users\Administrator\.cnot-signing\cnot-release.jks`; the password is in `password.dpapi` alongside it, protected by this Windows account. Back up the key and password securely; losing the key prevents future updates from installing over the existing app. GitHub stores signing material as encrypted repository secrets.
