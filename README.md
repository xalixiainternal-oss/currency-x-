# Currency X

A working currency converter (frankfurter.app) with a private vault behind it.

## Flow
1. Converter: convert exactly **4206.9 USD** (changeable in the setup wizard) -> auth screen.
2. First run: wizard (secret amount -> pattern x2 -> 6-digit PIN x2 -> optional decoy PIN).
3. Later runs: 3x3 pattern (3 misses = silently back to converter) -> PIN or fingerprint
   (3 wrong PINs = 10 min lock, shows only "Session expired").
4. Vault: Photos & Videos / Files / Notes. Real PIN or fingerprint -> real vault, decoy PIN -> separate empty vault.

## Security notes
- Files and notes: Jetpack Security `EncryptedFile` (Tink, AES-256-GCM), random file names, app-private storage + `.nomedia`.
- Metadata: Room on SQLCipher; passphrase kept in EncryptedSharedPreferences.
- Pattern/PIN: salted PBKDF2 hashes inside EncryptedSharedPreferences.
- All vault screens use FLAG_SECURE (no screenshots, blank recents thumbnail) and a converter-looking cover when paused.
- Auto-lock after 2 minutes without touch input.
- "Destroy vault" (real vault): deletes files, DB and the Keystore master key, then kills the process.
  Inside the decoy vault the same menu entry only clears the decoy data.
- Videos are decrypted to a short-lived cache copy for playback and removed on close / next launch.
- Biometric unlock always opens the real vault.

## Build
- CI: push to `main`, download `currency-x-debug-apk` from the Actions tab.
- Local: `gradle wrapper --gradle-version 8.10.2 && ./gradlew assembleDebug` (needs JDK 17 + Android SDK 34).

## Customising
- Currencies: `domain/model/Currency.kt`. Default trigger: `AuthManager.DEFAULT_TRIGGER`.
- Timeouts / attempts: constants at the bottom of `AuthManager`.
- API host: `FrankfurterApi.BASE_URL`.
