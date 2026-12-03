# Cnot

Android foundation for Cnot, using the same Supabase sign-in account as Crou. Cnot has a separate application ID and does not access Crou's data tables. Book features, data model, sync and the full settings actions are pending product planning.

## Build

Requires JDK 17 and Android SDK 36. Set `CNOT_SUPABASE_URL` and `CNOT_SUPABASE_PUBLISHABLE_KEY` to the same project URL and publishable key used by Crou. Never use a service role key in an app. Run `./gradlew :app:lint :app:testDebugUnitTest :app:assembleDebug`. GitHub Actions uses repository variables of the same names. Release signing and publishing are not configured yet.
