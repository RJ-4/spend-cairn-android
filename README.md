# spend-cairn-android

The Android app of [SpendCairn](https://github.com/RJ-4/spend-cairn), a personal expense tracker for users in India. A user logs in, records expenses, and sees what they really spent, separately from money they paid for others and expect back.

**Status:** app skeleton. It has the look (colours and fonts) and one temporary screen that says whether the server can be reached. There is no login and there are no expenses yet.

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

4. On Android 17 and later, allow **nearby devices** when the app asks. Without it, Android blocks the connection to your PC and the app says "Server not reachable". If you chose "Don't allow", turn it on in the app's settings on the phone.

The screen says **Server reachable**. Stop the backend, and within a few seconds it says **Server not reachable**. It checks every 5 seconds while the app is open, at once when you return to it, and when you tap **Check again**.

The command line also needs `JAVA_HOME` to point to a JDK 17 or later.

## Run the test version on a real phone

Connect the phone with USB debugging on. Then let the phone reach your PC through the cable:

```powershell
& "$env:ANDROID_HOME\platform-tools\adb.exe" reverse tcp:8080 tcp:8080
.\gradlew.bat installDebug "-Pspendcairn.testServerUrl=http://localhost:8080/"
```

The quotes matter in PowerShell. Run `adb reverse` again after you reconnect the phone.

## The two versions

| | Test version | Real version |
|---|---|---|
| Build | `.\gradlew.bat assembleDebug` | `.\gradlew.bat assembleRelease` |
| Name and ID | SpendCairn Test, `io.github.rj_4.spendcairn.debug` | SpendCairn, `io.github.rj_4.spendcairn` |
| Server | `http://10.0.2.2:8080/` (your PC, seen from the emulator) | `https://server.invalid/`, which never answers |
| To use another server | `"-Pspendcairn.testServerUrl=..."` | `"-Pspendcairn.serverUrl=https://.../"` |
| Plain HTTP | Only to `10.0.2.2` and `localhost` | Never |

Both can be on one phone. An address must end with `/`. Never commit a real server address.

The APKs are in `app/build/outputs/apk/`. The real one is not signed yet, so it cannot be installed. Signing comes with the first release.

## Tests

```powershell
.\gradlew.bat check                       # unit tests, lint, and the HTTPS check of the real version
.\gradlew.bat connectedDebugAndroidTest   # UI tests, needs a running emulator or phone
```

The unit test report is in `app/build/reports/tests/testDebugUnitTest/`, and the UI test report is in `app/build/reports/androidTests/connected/`.

## Technology

Kotlin, Jetpack Compose, Retrofit and OkHttp. Google login with Credential Manager comes later.

The fonts are [Hind](https://github.com/google/fonts/tree/main/ofl/hind) and [Laila](https://github.com/google/fonts/tree/main/ofl/laila), under the SIL Open Font License. The licences are in `app/src/main/assets/licenses/`.

## Documents

- [Specification](https://github.com/RJ-4/spend-cairn/blob/main/docs/spec.md)
- [Technical design](https://github.com/RJ-4/spend-cairn/blob/main/docs/technical-design.md)
