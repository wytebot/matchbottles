# Match Bottles — native Android game

Kotlin + Jetpack Compose. No WebView or game engine.

## Wired in this revision

- Home, level select, settings, gameplay, pause, carton reveal and celebration flows.
- Saved level progression, best moves and preferences.
- Native TextToSpeech commentary, tap tone and haptic feedback.
- Google Mobile Ads SDK integration:
  - Rewarded unit: `ca-app-pub-7659571551811657/3407193586`
  - Interstitial unit: `ca-app-pub-7659571551811657/7819055198`
  - Debug builds intentionally use Google's test ad unit IDs.
  - Release builds use the supplied live ad units.
  - Rewarded unlock is granted only from Google's earned-reward callback.
  - Interstitial is only attempted after every third completed level, never during an active round.
- Flutterwave v4 monthly card subscription with an in-app card sheet: PIN, OTP, address check and 3-D Secure (see Billing setup). For direct APK distribution only.
- Ad and billing SDK initialization at app launch.

## Google sign-in setup

1. In Google Cloud Console, configure the OAuth consent screen.
2. Create an **Android** OAuth client for package `com.matchbottles.game` with your SHA-1 (add one each for the debug key, upload key and Play App Signing key).
3. Create a **Web application** OAuth client and copy its client ID.
4. Add `GOOGLE_WEB_CLIENT_ID=<web client id>` to `gradle.properties`.

Sign-in shows identity only. There is no backend, so no cloud save and no server-side token verification. Signing out keeps local progress.

## Storage and orientation

Saves use SQLite (`SaveStore.kt`) with synchronous commits and a SharedPreferences mirror that rebuilds the database if it is lost. Existing saves are imported on first launch. The activity is locked to portrait.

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

### 3. Multiplayer

Multiplayer is pass-and-play for two players on one phone. Online and LAN play are not implemented.

## Technical notes

- `minSdk 24` is required by the current Google Mobile Ads SDK.
- Google Mobile Ads SDK: `25.6.0`.
- `compileSdk 35`, Java 17, Kotlin 2.0.21, AGP 8.7.3.
- Debug builds use Google's test ad units. Never test live ads by repeatedly clicking them.

## Verification

The source archive was inspected and the integration changes were applied. An Android Gradle build and physical-device purchase/ad test were **not run** in this environment because no Gradle executable or wrapper is available here. Run `./gradlew assembleDebug` (or Android Studio sync/build) and test on a real device before release.
