# Match Bottles — native Android game

Kotlin + Jetpack Compose. No WebView or game engine.

## Wired in this revision

- Home, level select, settings, gameplay, pause, carton reveal and celebration flows.
- Code-drawn crate with a hinged lid and slot pads (tick = right, cross = wrong), plus drawn trick badges, stars and medals.
- A two-step guide on the first level, and press-and-hold slot pins on Medium and Hard.
- Tasting Shelf: all 100 drinks by brand, one unlocked per completed level.
- Daily puzzle (Medium, six world drinks, no hints) with a streak, dated by the phone's clock.
- Race rematch: the host restarts from the results screen with new puzzles.
- Match sparks and combo callouts, Music / SFX / Haptics toggles in the pause dialog, and a live progress strip in races.
- Saved level progression, best moves and preferences.
- Sound effects, background music and haptic feedback.
- Google Mobile Ads SDK integration:
  - Rewarded unit: `ca-app-pub-7659571551811657/3407193586`
  - Interstitial unit: `ca-app-pub-7659571551811657/7819055198`
  - Debug builds intentionally use Google's test ad unit IDs.
  - Release builds use the supplied live ad units.
  - Rewarded unlock is granted only from Google's earned-reward callback.
  - Interstitial is only attempted when you move on from your 3rd, 6th, 9th... newly completed level. Replays and races never count.
- Flutterwave v4 monthly card subscription with an in-app card sheet: PIN, OTP, address check and 3-D Secure (see Billing setup). For direct APK distribution only.
- Ad and billing SDK initialization at app launch.

## Undo

In single player, UNDO SWAP takes back your last swap. It counts as a move, goes back one step only, and is unavailable when that move would set off a trick.

## Code layout

Under `app/src/main/java/com/matchbottles/game/`:

- `MainActivity.kt`: game state, rules and navigation.
- `GameScreen.kt`, `GamePopups.kt`: the board screen and its popups.
- `MenuScreens.kt`, `SetupScreen.kt`, `RoomScreens.kt`, `Shelf.kt`: menus, Home, race rooms and the Tasting Shelf.
- `BottleGrid.kt`, `Crate.kt`, `Art.kt`: bottles, crate and drawn icons.
- `Net.kt`, `Race.kt`, `Daily.kt`: local networking, race standings and daily-puzzle dates.

## Google sign-in setup

1. In Google Cloud Console, configure the OAuth consent screen.
2. Create an **Android** OAuth client for package `com.matchbottles.game` with your SHA-1 (add one each for the debug key, upload key and Play App Signing key).
3. Create a **Web application** OAuth client and copy its client ID.
4. Add `GOOGLE_WEB_CLIENT_ID=<web client id>` to `gradle.properties`.

Sign-in shows identity only. There is no backend, so no cloud save and no server-side token verification. Signing out keeps local progress.

## Storage and orientation

Saves use SQLite (`SaveStore.kt`) with synchronous commits and a SharedPreferences mirror that rebuilds the database if it is lost. Existing saves are imported on first launch. The activity is locked to portrait.

## Release signing and the App Bundle

The CI workflow (`.github/workflows/android.yml`) builds a signed `.aab` from a release keystore. The keystore and its passwords live only in GitHub secrets. Never commit them.

Create the upload key once. On a phone, the easiest route is GitHub Codespaces in the browser: open the repository, press `.`, then use the terminal:

```
keytool -genkeypair -v -keystore upload-key.jks -keyalg RSA -keysize 2048 -validity 10000 -alias upload
```

Choose a store password and a key password, and write them down in a password manager. Then:

1. Turn the keystore into text: `base64 -w0 upload-key.jks > upload-key.b64` and open `upload-key.b64`.
2. Download `upload-key.jks` from Codespaces, then delete the Codespace's copy: `rm upload-key.jks upload-key.b64`.
3. In the GitHub website (mobile browser works), open the repository, then Settings, then Secrets and variables, then Actions, then New repository secret. Create these secrets:
   - `RELEASE_KEYSTORE_BASE64`: the text from `upload-key.b64`
   - `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS` (`upload`), `RELEASE_KEY_PASSWORD`
   - `GOOGLE_WEB_CLIENT_ID` (optional, for sign-in)
4. Run the workflow manually (Actions, then Android build, then Run workflow). Download the `.aab` from the run's artifacts.

Use Play App Signing when you upload to Play: Play holds the app signing key and this keystore is only the upload key. Keep a backup of `upload-key.jks` somewhere safe. If it is lost, Play support can reset the upload key, but that takes time.

Each upload needs a higher version code. The workflow uses the run number, so every run is newer than the last.

## AdMob configuration

The supplied AdMob App ID is configured as the Android manifest default:

`ca-app-pub-7659571551811657~5887539779`

The supplied ad-unit IDs are configured in `AdsManager.kt`:

- Rewarded: `ca-app-pub-7659571551811657/3407193586`
- Interstitial: `ca-app-pub-7659571551811657/7819055198`

The value containing `~` is the **AdMob App ID**, not an interstitial ad-unit ID. Values containing `/` are ad-unit IDs. Debug builds intentionally use Google's test ad units; release builds use the supplied live IDs.

You can override the App ID at build time with `-PADMOB_APP_ID=...` if needed.

### 2. Billing setup (Flutterwave v4)

1. In Vercel, import the project with `billing-server` as the root directory.
2. Enable Firestore in your Firebase project and create a service account key. Keep it out of git and the app. Your Firestore rules must not give clients access to the `billing_*` collections.
3. Set the variables in `billing-server/.env.example`, then redeploy.
4. In the Flutterwave dashboard, set the webhook URL to `<PUBLIC_URL>/api/webhook` and the secret hash to `FLW_SECRET_HASH`.
5. Add `BILLING_URL=<PUBLIC_URL>` to `gradle.properties` and rebuild.
6. Test with sandbox credentials before switching to the live keys and base URL.

Before going live: confirm with Flutterwave that your account is approved for direct card charges and recurring payments.

Known limit: the subscription is tied to the install. After a reinstall or a new phone, Pro does not carry over and renewal cannot be cancelled in the app; cancel it by setting `autoRenew` to `false` and `nextAttempt` to `null` on their `billing_sub` document in Firestore.

### 3. Race rooms over Wi-Fi or a hotspot

A room lets up to five friends race the same levels. No server or internet is needed: everyone is on the same Wi-Fi, or one phone turns on a hotspot and the others join it.

- The host taps Friends, Create a room, sets the rules (race to level 10, 20, 30 or 50, difficulty and bottles), enters a name and taps Create room.
- The room shows a six-character code. Share it with the Share button, or read it out. Friends tap Friends, Join a room, enter their name and the code, and tap Find room. If the room is not found, they type the host's address (shown on the host's screen with a Copy button).
- Joining is open until the host taps START RACE. After that the room is locked and nobody new can join.
- Race rules are the same for everyone: the level clock is always on and keeps running while paused, and each player gets 3 hints for the whole race (Pro included, no ad hints). A race hint counts as a move.
- Tremor and Sneaky use the same random seed on every phone, so players in the same position get the same result.
- Racing never changes solo progress, stars, best moves or your own difficulty and bottle choices.
- Everyone sees a 3, 2, 1 countdown and starts together. Each level is the same puzzle for every player.
- The race clock shows minutes, seconds and milliseconds. The first player to reach the target level wins. The results page then shows every player's position, with medals, and the race ends for everyone.
- The host can cancel the room at any time. Leaving or a dropped connection ends the room for that player; the rest of the room carries on until the host closes it.
- Port 47800 must be free on the host's phone, and the app needs local network access.
- Online play over the internet is not implemented.

## Technical notes

- `minSdk 24` is required by the current Google Mobile Ads SDK.
- Google Mobile Ads SDK: `25.6.0`.
- `compileSdk 35`, Java 17, Kotlin 2.3.0, AGP 8.7.3.
- Debug builds use Google's test ad units. Never test live ads by repeatedly clicking them.

## Verification

The latest fixes were checked by reading the code. An Android Gradle build and device tests were **not run**, because no Android SDK was available. Build with `gradle :app:assembleDebug` (or push to GitHub and let the Android build workflow do it) and test on real phones before release.
