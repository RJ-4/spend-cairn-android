# spend-cairn-android

The Android app of [SpendCairn](https://github.com/RJ-4/spend-cairn), a personal expense tracker for users in India. A user logs in, records expenses, and sees what they really spent, separately from money they paid for others and expect back.

**Status:** expenses are being built. The app has the login screen, the privacy notice and the screens for "not open yet", "update required" and "no connection". After login it shows **Home**: the totals of a week, month, year or chosen days, and one stone for each category. A bar at the bottom leads to the expense list, with totals and filters, and its add button opens the form for a new expense. A tap on an expense in the list opens it, to edit or delete. Your avatar opens **Profile**, to change your name, read the privacy notice, see the app version, log out and delete your account with all its expenses.

## What it will do

- Let the user log in with Google, then add, edit and review expenses
- Show data from the [backend](https://github.com/RJ-4/spend-cairn-api), which makes all the decisions and calculates every total
- Store no expenses on the phone

It needs Android 10 or later and an internet connection.

## What you need

- Android Studio, which brings a JDK and an emulator
- The Android SDK with platform **37.0** (Android Studio: Settings, Languages & Frameworks, Android SDK)

Gradle does not need to be installed. `gradlew` downloads the right version and checks it.

## Run the test version on the emulator

1. Start the [backend](https://github.com/RJ-4/spend-cairn-api) on this PC, port 8080.
2. Start an emulator in Android Studio (Device Manager).
3. Open this folder in Android Studio and press **Run**. Or use PowerShell in this folder:

   ```powershell
   $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"   # where the SDK is
   .\gradlew.bat installDebug
   ```

   Then open **SpendCairn Test** on the emulator.

4. On Android 17 and later, allow **nearby devices** when the app asks. Without it, Android blocks the connection to your PC and the app says "No connection". If you chose "Don't allow", turn it on in the app's settings on the phone.

The login screen appears. With the backend stopped, the app says **No connection** instead, and **Retry** tries again.

The command line also needs `JAVA_HOME` to point to a JDK 17 or later.

## Run the test version on a real phone

This works the same with a USB cable and with wireless debugging.

**Once:** add this line to `.gradle\gradle.properties` in your Windows user folder (`%USERPROFILE%`). Create the file if it is missing. Without the line, the app calls `http://10.0.2.2:8080/`, which is your PC only on the emulator, and a phone shows **No connection** after a few seconds.

```properties
spendcairn.testServerUrl=http://localhost:8080/
```

Then choose **File > Sync Project with Gradle Files** in Android Studio.

**Each time the phone connects:**

1. Start the [backend](https://github.com/RJ-4/spend-cairn-api) on this PC, port 8080.
2. Connect the phone: plug in the cable with USB debugging on, or turn on **Wireless debugging** in the phone's developer options, on the same Wi-Fi as the PC. The first time, pair it in Android Studio (Device Manager, **Pair Devices Using Wi-Fi**).
3. In PowerShell on your PC, in any folder, make port 8080 of the phone lead to your PC:

   ```powershell
   & "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
   ```

4. In Android Studio, choose the phone and press **Run**. Or use `.\gradlew.bat installDebug` in PowerShell in this folder.

The link of step 3 is gone when the phone disconnects: after the cable is pulled out, Wi-Fi drops, wireless debugging is turned off, or the phone or PC restarts. If the app says **No connection** again, repeat step 3 and press **Retry**. This shows whether the link is there:

```powershell
& "$env:LOCALAPPDATA\Android\Sdk\platform-tools\adb.exe" reverse --list
```

With more than one device, such as a phone and an emulator, `adb` asks which one. `adb.exe devices` lists their names, and `adb.exe -s NAME reverse tcp:8080 tcp:8080` chooses one. With the line above in place, the emulator needs the link too.

## Log in with Google on your phone

This is a real Google login with the test version, against the backend on your PC. It needs a backend with login sessions (step 2.3 of the [plan](https://github.com/RJ-4/spend-cairn/blob/main/docs/plan.md)), which the branch `feat/20-phase-2-login` has. With an older one, the app says that it could not log you in.

The privacy notice comes from the backend (step 2.6 of the plan). The login screen links to it, and your first login with **Continue with Google** accepts it. When its version goes up, the app shows the new text the next time you open it, with a button to accept it and one to log out instead. With a backend that does not have the notice yet, the login screen says that it could not be loaded, and nothing asks you to accept it.

**Once**

1. In Google Cloud, create a "Web" client ID, and an "Android" client ID with the package name `io.github.rj_4.spendcairn.debug` and the SHA-1 fingerprint of your PC's debug key. This command, in PowerShell in this folder, shows it under `Variant: debug`:

   ```powershell
   .\gradlew.bat signingReport
   ```

2. Give the app the Web client ID, as [Set up Google login](#set-up-google-login) describes.
3. Give the backend the same ID and your email address. In the `spend-cairn-api` folder, open its local settings:

   ```powershell
   notepad src\main\resources\application-local.yml
   ```

   Fill in these two lines, or add them. Several addresses are separated by commas. This file holds passwords and is never committed.

   ```yaml
   SPENDCAIRN_GOOGLE_CLIENT_ID: 'YOUR_WEB_CLIENT_ID.apps.googleusercontent.com'
   SPENDCAIRN_ALLOWED_EMAILS: 'you@example.com'
   ```

**Each time**

4. In the `spend-cairn-api` folder, get the branch and start the backend with your local settings. Leave the window open.

   ```powershell
   git fetch
   git switch feat/20-phase-2-login
   git pull
   $env:SPRING_PROFILES_ACTIVE = "local"
   .\gradlew.bat bootRun --no-daemon
   ```

5. Connect the phone and install the app, as [Run the test version on a real phone](#run-the-test-version-on-a-real-phone) describes.

6. Open **SpendCairn Test**, allow **nearby devices** if it asks, and tap **Continue with Google**. The screen then shows your name. An address that is not on the list sees **SpendCairn is not open yet**.

## Set up Google login

Both versions need the **Web** client ID of the Google Cloud project. The server checks the login against it. It is not committed, so add this line to `.gradle\gradle.properties` in your Windows user folder (`%USERPROFILE%`), without quotes:

```properties
spendcairn.googleClientId=YOUR_WEB_CLIENT_ID.apps.googleusercontent.com
```

Without the line the app builds, but Google login fails.

Google Cloud also needs one **Android** client ID for each version, with its ID from the table below and the SHA-1 fingerprint of the key that signs it. The test version is signed with your PC's debug key, and the real version with [the app's signing key](#the-signing-key). You write these two IDs nowhere: Google itself uses them to recognise the app.

| Client in Google Cloud | Type | Where its ID goes |
|---|---|---|
| Server | Web | `spendcairn.googleClientId` here, and `SPENDCAIRN_GOOGLE_CLIENT_ID` of the backend. The same ID in both, for the test version and the real one. |
| Test version | Android, `io.github.rj_4.spendcairn.debug` | Nowhere |
| Real version | Android, `io.github.rj_4.spendcairn` | Nowhere |

## The two versions

| | Test version | Real version |
|---|---|---|
| Build | `.\gradlew.bat assembleDebug` | `.\gradlew.bat assembleRelease` |
| Name and ID | SpendCairn Test, `io.github.rj_4.spendcairn.debug` | SpendCairn, `io.github.rj_4.spendcairn` |
| Server | `http://10.0.2.2:8080/` (your PC, seen from the emulator) | `https://server.invalid/`, which never answers |
| To use another server | `spendcairn.testServerUrl` | `spendcairn.serverUrl` |
| Plain HTTP | Only to `10.0.2.2` and `localhost` | Never |

Both can be on one phone. An address must end with `/`. Never commit a real server address.

The APKs are in `app/build/outputs/apk/`. Without [the signing key](#the-signing-key), the real version is `app-release-unsigned.apk`, which no phone installs.

## Run the real version on your phone

It reaches the server on the internet, over HTTPS only. It needs [the signing key](#the-signing-key).

1. Add this line, with your server's address, to `.gradle\gradle.properties` in your Windows user folder (`%USERPROFILE%`). Create the file if it is missing. Do not use the `gradle.properties` in this folder, which is in Git. The name must be exactly `spendcairn.serverUrl`: `spendcairn.testServerUrl` sets the address of the test version instead.

   ```properties
   spendcairn.serverUrl=https://YOUR_ADDRESS/
   ```

2. Connect the phone by cable or with wireless debugging, and run this in PowerShell in this folder:

   ```powershell
   $env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"   # where the SDK is
   .\gradlew.bat installRelease
   ```

3. Turn Wi-Fi off and open **SpendCairn**. It shows the login screen.

Without the line, the app installs but never reaches a server. If it says **No connection** with the line in place, open `https://YOUR_ADDRESS/actuator/health` in the phone's browser. If that does not show `UP` either, the problem is not in the app.

The APK and the files in `app/build/` hold the address. Give the APK only to the people who use the app, and never put it in Git or anywhere public.

A phone that has a version signed with another key, such as a debug key, refuses the new one. Uninstall the old app once. Expenses stay on the server, and you log in again.

## The signing key

Android installs a new version over the old one only if both have the same key. **Whoever has the key and its password can make an update that your users' phones accept, and without them no update is possible.** Never put either in Git, a chat or an email. [Decision 0024](https://github.com/RJ-4/spend-cairn/blob/main/docs/decisions/0024-the-app-signing-key.md) says why it is kept this way.

**Create it, once.** In PowerShell on your PC. `keytool` comes with the JDK and asks twice for a password. Use a long one of letters and digits only, because Gradle reads a `\` or a character outside English differently.

```powershell
New-Item -ItemType Directory -Force "$env:USERPROFILE\.spendcairn"
keytool -genkeypair -keystore "$env:USERPROFILE\.spendcairn\release.p12" -storetype PKCS12 -alias spendcairn -keyalg RSA -keysize 4096 -validity 10000 -dname "CN=SpendCairn"
```

**Tell Gradle.** Add these lines to `.gradle\gradle.properties` in your Windows user folder, with `/` in the path:

```properties
spendcairn.keystoreFile=C:/Users/YOUR_NAME/.spendcairn/release.p12
spendcairn.keystorePassword=YOUR_PASSWORD
```

**Back it up.** Keep a copy of `release.p12` and the password in two places that are not this PC. Check each copy: this asks for the password and must show the same SHA-256 fingerprint as the original.

```powershell
keytool -list -v -keystore "PATH_OF_THE_COPY\release.p12" -alias spendcairn
```

**Set up the login.** The command above also shows the SHA-1 fingerprint. Give it to the Android client of the real version in Google Cloud (**Google Auth Platform > Clients**).

## Release a new version

In PowerShell in this folder, on your PC:

1. In `app/build.gradle.kts`, add 1 to `versionCode` and raise `versionName`, in a pull request. The server compares `versionName` with its minimum version.
2. Connect your phone and run `.\gradlew.bat installRelease`. It installs over the previous version.
3. Open the app. Check that you are still logged in, and that **Profile** shows the new version.
4. Share `app/build/outputs/apk/release/app-release.apk` with the people who use the app, for example through Google Drive, shared with them only.
5. Raise the server's minimum version only when old versions must stop ([design 9](https://github.com/RJ-4/spend-cairn/blob/main/docs/technical-design.md#9-android-app)).

## Tests

```powershell
.\gradlew.bat check                       # unit tests, lint, and the HTTPS check of the real version
.\gradlew.bat connectedDebugAndroidTest   # UI tests, needs a running emulator or phone
```

The unit test report is in `app/build/reports/tests/testDebugUnitTest/`, and the UI test report is in `app/build/reports/androidTests/connected/`.

On every push, GitHub runs both, the UI tests on an emulator that Gradle creates. Each run has the reports as a download. `check` fails if the unit tests cover less than 80% of the lines. Composables, the files that only draw screens, the table of colours, `MainActivity` and generated code are not counted; `app/build.gradle.kts` says why. For the coverage report:

```powershell
.\gradlew.bat koverHtmlReport      # app/build/reports/kover/html/
```

GitHub also scans the code with [Semgrep](https://semgrep.dev/docs/) and the libraries in `app/gradle.lockfile` with [Trivy](https://trivy.dev/). A high or critical finding fails the run (SEC-7). Both use current rules and vulnerability lists, so a run can fail although nothing here changed. To run the same scans here (they need uv and Trivy installed):

```
uvx semgrep@1.190.0 scan --config p/default --metrics=off --strict
trivy fs --scanners vuln --severity HIGH,CRITICAL --include-dev-deps --exit-code 1 .
```

Semgrep prints findings of every level, and findings alone do not fail it. In CI, a later step fails the run on `ERROR`, `HIGH` and `CRITICAL`.

## Change a library

`app/gradle.lockfile` holds the exact version of every library that the app and its tests run with, and the build fails if it would use another. After adding, removing or updating one, write the file again and commit it:

```powershell
.\gradlew.bat :app:dependencies --write-locks
```

## Technology

Kotlin, Jetpack Compose, Retrofit, OkHttp, and Credential Manager for Google login.

The fonts are [Hind](https://github.com/google/fonts/tree/main/ofl/hind) and [Laila](https://github.com/google/fonts/tree/main/ofl/laila), under the SIL Open Font License. The licences are in `app/src/main/assets/licenses/`.

## Documents

- [Specification](https://github.com/RJ-4/spend-cairn/blob/main/docs/spec.md)
- [Technical design](https://github.com/RJ-4/spend-cairn/blob/main/docs/technical-design.md)
