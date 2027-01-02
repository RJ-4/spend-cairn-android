# AGENTS.md

Instructions for coding agents working on `spend-cairn-android`, the Android app of SpendCairn: Kotlin, Jetpack Compose, Credential Manager, Retrofit and OkHttp.

**Read [`../AGENTS.md`](https://github.com/RJ-4/spend-cairn/blob/main/AGENTS.md) first.** It has the rules for all SpendCairn repositories: how we work, approval before commits, privacy, and how to keep these files current. This repository is normally cloned inside `spend-cairn`, so the shared documents are in `../docs/`. If they are not there, use the link.

## Status and layout

The theme, login, the data layer for expenses, Home, which is the first screen after login, the expense list with its search, filters and sort order, the list of collections beside it, the expense form, the Analysis screen with its Breakdown, Trend and Compare tabs, and a Chat tab that only says "Coming soon". A bottom bar switches between Home, the list, Analysis and Chat. Its add button opens the form for a new expense, and a tap on a row of the list the form of that expense, which can be edited and deleted there. The avatar opens Profile.

All code is in `app/`, package `io.github.rj_4.spendcairn`:

| Path in `app/src/main/` | Contents |
|---|---|
| `java/.../data/` | Retrofit interfaces and repositories, the encrypted token store, Google sign-in, the profile (`ProfileRepository.kt`), the expense models (`Expenses.kt`), the collections (`Collections.kt`, `CollectionApi.kt`, `CollectionRepository.kt`), the models of the home screen and the reports (`Summary.kt`, `Breakdown.kt`, `Trend.kt`, `Comparison.kt`), amounts (`Amounts.kt`), the date in India (`Dates.kt`) and the last used payment mode (`PaymentModeStore.kt`) |
| `java/.../ui/session/` | `SessionViewModel` and `SessionState` (login, logout, the privacy notice and what blocks the app) and their screens |
| `java/.../ui/signedin/` | What a user who is in sees. `MainTabs` switches between Home, the list, Analysis and Chat, with the `BottomBar`, `ExpenseScreens` between them and the expense form, and `ProfileOver` between all of those and Profile. |
| `java/.../ui/home/` | Home: its stones (`CategoryPile`) and `HomeViewModel`. Its texts are in `res/values/strings_home.xml`. |
| `java/.../ui/list/` | The expense list, its sort panel (`SortButton.kt`), its filter screen for the categories, and `ExpenseListViewModel`. `DatesScreen.kt` is the date picker of Analysis. Its texts are in `res/values/strings_list.xml`. |
| `java/.../ui/expense/` | What the expense screens share: names, icons and stone colours of categories and payment modes, the category badge, the top of a screen (`ScreenHeader`), the avatar that opens Profile (`ProfileButton`), what is shown while expenses are not there (`LoadingScreen.kt`), the panel of choices (`ChoiceSheet`), the search icon and box (`SearchBox.kt`), the marking of searched words (`Highlight.kt`), the title with its two tabs (`ExpensesTitle.kt`), the periods with their bar and panel (`Period.kt`, `PeriodBar.kt`, `PeriodSheet.kt`), the days of the date pickers (`DayWords.kt`) and what makes them fit a narrow screen (`FitWidth.kt`) |
| `java/.../ui/expenseform/` | The form for an expense: what was typed and its rules (`ExpenseDraft`), what it shows (`ExpenseFormState`), and for a new and for a stored expense a ViewModel. Both share `CollectionPicker` for the panel that ticks collections (`WhichCollectionsScreen.kt`, texts in `res/values/strings_collections_form.xml`). `EditExpenseScreen` puts the delete and "changed elsewhere" dialogs over the shared `ExpenseFormScreen`. |
| `java/.../ui/analysis/` | The Analysis screen: its frame and bar (`AnalysisScreen.kt`), the view that its tabs share (`AnalysisViewModel`), and for each tab a screen and a ViewModel of its own, such as `BreakdownViewModel`, and the panel of months (`MonthSheet.kt`). Its texts are in `res/values/strings_analysis.xml`. |
| `java/.../ui/collections/` | The list of collections, the second tab of the Expenses page, with its period, sort and search, and `CollectionsViewModel`. Its texts are in `res/values/strings_collections.xml`. |
| `java/.../ui/collection/` | One collection over the main screens: its screen, a new one, choosing its expenses, renaming and deleting. `CollectionRoute` is the entry, and `CollectionHost.kt` keeps which one is open (`CollectionSteps`). It reuses the rows of the list, and Home's totals and stones. Its texts are in `res/values/strings_collection.xml`. |
| `java/.../ui/chat/` | The Chat tab: its title, the avatar and a drawing with "Coming soon". Its texts are in `res/values/strings_chat.xml`. |
| `java/.../ui/profile/` | Profile, the screen that changes the display name, the privacy notice from there and the screen that deletes the account, with `ProfileViewModel`. `SessionViewModel` sends the deletion, because it ends the session. Its texts are in `res/values/strings_profile.xml`. |
| `java/.../ui/theme/` | Taxi colours and fonts |
| `res/xml/network_security_config.xml` | HTTPS only. `app/src/debug/` replaces it so the test version can reach the PC. |

`app/src/sharedTest/` holds the fakes that the unit tests and the UI tests share.

`app/gradle.lockfile` lists every library the app and its tests run with. Gradle writes it, not you. When it writes locks, Gradle also writes `settings-gradle.lockfile`, which is committed too.

Android Studio's project sync copies the locked configurations, so locking is not strict during a sync (see `app/build.gradle.kts`). The command line and CI never sync, so open the project in Android Studio and sync it after a change to locking.

Exact versions are in `gradle/libs.versions.toml`. Its comment says why some are not the newest, so read it before you update one.

## Commands

PowerShell, in this folder, with `ANDROID_HOME` set (see `README.md`). Quote every `-P` argument, because PowerShell splits it at the dot.

```powershell
.\gradlew.bat installDebug                 # build and install the test version
.\gradlew.bat assembleDebug assembleRelease   # build both versions
.\gradlew.bat check                        # unit tests, 80% coverage, lint, HTTPS check of the real version
.\gradlew.bat koverHtmlReport              # coverage report
.\gradlew.bat :app:dependencies --write-locks   # after changing a library
uvx semgrep@1.190.0 scan --config p/default --metrics=off --strict
.\gradlew.bat connectedDebugAndroidTest    # UI tests, needs an emulator or phone
.\gradlew.bat testDebugUnitTest --tests "*SessionViewModelTest"
.\gradlew.bat connectedDebugAndroidTest "-Pandroid.testInstrumentationRunnerArguments.class=io.github.rj_4.spendcairn.ui.session.SessionRouteTest"
```

The `class` argument takes one class: of a list with commas, only the first ran.

`gradlew` must be committed as executable, or Linux cannot run it. This Windows clone ignores file modes, so add it with `git add --chmod=+x gradlew` and check that `git ls-files -s gradlew` shows `100755`.

## Rules for this code

Section 9 of the design explains these.

- **Layers:** Compose screen, ViewModel, repository, Retrofit API. A screen shows state and passes on actions, the ViewModel holds the screen's logic, and only repositories call the API.
- **Packages:** one `ui/<feature>/` per screen or feature, and one shared `data/`, because several screens use the same repository. This differs from "feature, then layer" in the shared rules.
- **Colours** come from `TaxiTheme.colors`, which has the names in `theme.css`. Never write a colour in a screen.
- **Local network:** Android 17 blocks the PC's address until the user allows "nearby devices". The permission belongs to the test version only, so keep it in `app/src/debug/`.
- **No expenses on the phone:** no local database or cache of them (APP-4).
- **Totals come from the server.** The app may repeat the server's checks for quick feedback, but it does not calculate totals. On Home it also does not sort or filter categories, or work out the days of a period.
- **Amounts:** show, read and send them with the functions in `data/Amounts.kt`, never through floating-point numbers or a locale's formatter, and compare with `compareTo`. In its patterns write `[0-9]`: on Android `\d` also matches digits of other scripts, which the unit tests on the PC do not show.
- **No secrets in the APK.** Anyone can open it and read it. The session token is stored encrypted and left out of phone backups.
- **API calls** go through `apiClient`, which adds the app version and the token, and `apiCall` or `apiCommand`, which turn errors into `ApiFailure`.
- **The Google Web client ID** is the Gradle property `spendcairn.googleClientId`, kept with the server's address. It ends up in the APK, but never in Git.
- **The signing key** is named, with its password, by two properties in the same file (see `README.md`). Never open the key or print the password. Without them the real version is unsigned and `installRelease` does not exist, as in CI.
- **The server's address** is in `gradle.properties` in the owner's user folder (see `README.md`). Never open or print that file. A build of the real version holds the address, so never print or search its built files. When you build it, also with `check`, pass `"-Pspendcairn.serverUrl=https://server.invalid/"`, which overrides the file.
- **The privacy notice** is accepted only by a tap: the button of the notice screen, or "Continue with Google" for a user who never accepted one. A notice without a title or text counts as not loaded.
- **Session failures** (session over, notice required, app too old) reach `SessionViewModel` through `sessionFailures` of `ExpenseRepository`, `ProfileRepository` and `CollectionRepository`, so screens do nothing about them. A new repository for signed-in screens must report them too.
- **Signed-in ViewModels** live in `SessionViewModel.signedIn`, which is cleared when the user is no longer in. Keep expenses and typed text in a ViewModel, never in `rememberSaveable`, which logout does not clear.
- **What must survive the end of the process,** such as typed text or the chosen tab, goes in `SessionViewModel.drafts`, which logout empties. `rememberSaveable` comes back after the process ended, also when another account logs in then. So `SignedInScreen` files what its screens save under the session (`SavedForThisSession`): keep them inside it. A `SavedStateHandle` that a signed-in ViewModel creates for itself is never saved. A session failure, such as a new notice, also leaves those screens and drops their `rememberSaveable`, so a screen that must come back with its typed text keeps that it is open in `drafts` too (see `ProfileOver`).
- **A Retrofit parameter that is a `List`** needs `@JvmSuppressWildcards` on its type, or the call fails when it is first made.
- **Category badge:** TalkBack skips it, so write the category's name next to it.
- **A live region** goes on the text that changes, not on the button around it: Android reports the text's own node as changed.
- **To reset a remembered value,** such as a scroll position, give it to `rememberSaveable` as an input. `key()` around `rememberScrollState()` crashed Compose when a longer text replaced a shorter one. An input does not reset what a `SaveableStateHolder` restores, so remove that screen's state there (see `MainTabs`).
- **Unknown fields** in server responses are ignored, so the server can add new ones.
- **After a save, edit or delete,** reload the home, list and analysis data: load on each value of `ExpenseRepository.changes`, as Home, the list and the ViewModels of the Analysis tabs do. `CollectionRepository.changes` is the same number, so what shows collections loads on it too. A tick does not raise it, or quick ticks would reload every screen and could reach the limit of requests (LIM-1): the screen that ticks keeps its own ticks and calls `announceTicks` once when it is closed and answered (`ChooseViewModel`).
- **A new day:** the app can stay in memory for days, so a screen that shows a period or "Today" checks `todayInIndia()` on each resume and loads again when it changed.
- **The display name** is held by `SessionState.LoggedIn`. Every answer with an account goes through `ProfileRepository.names`, so that the new name shows everywhere at once. Give up a load that is under way before a rename, or its answer brings the old name back.
- **A write is not cancelled** with the screen that asked for it, and counts as a change when its outcome is unknown, so that the user does not add an expense twice. A call that only lists never raises `changes`, or the list that loads on it would load for ever.
- **A chain of calls stops with its screen,** such as add, view and edit after a lost answer: only each write by itself is finished. So a form cannot be closed while it saves.
- **A save whose answer was lost** may be stored, and the user may type more before "Retry". Compare the stored expense with every value that was sent, not only with what the form holds now, or the own save looks like a change elsewhere and the new typing is dropped (see `compare` in `EditExpenseViewModel`).
- **What the phone keeps about a user,** such as typed text or the last payment mode, is forgotten in `SessionViewModel.showLogin`, so that the next account never gets it.
- **A sent deletion of the account** may have happened although no answer came. So it is finished even when the app closes, its outcome is kept as unknown until the server says otherwise, and it is said that nothing was deleted only when that is known (`SessionViewModel.deleteAccount`).
- **An old ViewModel can answer late,** such as after the activity was closed and opened again. The deletion is sent with the token of its own session, and changes nothing when the phone holds another one.
- **A screen whose colour does not follow light and dark,** such as the yellow one that deletes the account, sets the signs of the system bars itself and puts them back (`DarkSystemBarIcons`).
- **Days such as "Yesterday"** are worked out from the ViewModel's clock when they are chosen, because a screen can stay open past midnight.
- **The search box** stands outside what scrolls, in place of the title: an open keyboard can make the screen low, and a field that moves into the list loses the cursor.
- **A screen with a text field applies the keyboard inset,** such as with `imePadding()`: the app draws edge to edge, so the window does not shrink by itself and the keyboard covers the end of the screen.
- **Scroll to a message only after a refused "Save"** (`ExpenseFormState.refusals`), not when a message appears, or typing moves the form.
- **Before a sheet or dialog opens over the form, clear the focus.** A field that keeps the cursor brings the keyboard back when the window above it closes, and "Save" moves up under the user's finger.
- **Controls are at least 48 dp** high and wide, also where the design has less. The exceptions are the days of a date picker that `shrunkToFit` makes smaller, and on a screen narrower than 360 dp the days of the period panel's calendar.
- **A text field keeps its name when it has text.** A hint that goes away takes the name with it, so then give it to something in the field (see `SearchBox`).
- **Material's date pickers need 360 dp.** With the largest display size a phone has 320 dp, so put `shrunkToFit(PICKER_WIDTH)` on them.
- **KDoc:** every class, object, interface, function and composable has it, private and test ones too. Say the purpose and use `@param`, `@property`, `@return` and `@throws`. If nothing is thrown, write "Throws no exceptions."

## Design

- `../designs/final/README.md` has the rules for colours, type and shapes, and lists what the pictures do not draw. The pictures are in `../designs/final/screens/`.
- If a picture and the specification disagree about what the app does, the specification wins.
- Every screen must work in light and dark mode, with larger text and with TalkBack. Colour is never the only signal (UX-1, UX-2).
- To compare screenshots with the pictures, give the emulator the design's size of 360 x 800 dp: `adb shell wm size 720x1600` and `adb shell wm density 320`, and `reset` afterwards.
- From font scale 1.3 (`LARGE_TEXT` in `ui/list`), put what stands side by side under each other, or words break in the middle. The form stacks only above 1.5 (`LARGE_TEXT` in `FormParts.kt`): at 2.0, three of its buttons side by side break words.
- A `FlowRow` with `weight` wraps by each child's own width, then gives them equal ones, which broke the tab names. Set `maxItemsInEachRow` from the widest (see `Tabs` in `AnalysisScreen.kt`).
- Never give an amount a fixed share of a row, such as `weight`: a number breaks between its digits, also below font scale 1.3 and with crores at 1. Give it the width it needs, with `widthIn` or as `AmountStrip` does, and test that it has one line.
- Put a label and a value of any length in a `FlowRow` (see `CategoryChoice`): a weighted label broke "Category" into three lines with large text.
- A line of Compose stays as high as its font when only `lineHeight` is made smaller. Laila is 1.55 em high and the design's lines of it 1.15 to 1.25, so make the space around the text smaller, or use `LineHeightStyle.Mode.Tight` with `Trim.Both` (see `BillField`).

## Testing

- Unit tests for ViewModels and for converting and showing amounts.
- Composables do not count towards the 80% coverage, because UI tests check them on an emulator. ViewModels, repositories and amount handling do count.
- The lambdas inside a composable are not left out by the annotation filter. `*Screen.kt` anywhere under `ui/` is left out already. Another file that only holds a screen or a drawing needs its own line under `kover` in `app/build.gradle.kts`, with the reason.
- To test what scrolls, show the screen in a short `Box` with `consumeWindowInsets`, so that neither the phone's size nor its keyboard decides what is seen (see `AddExpenseTest`).
- For screenshots of made-up states, use a temporary instrumented test, install both APKs and run it with `adb shell am instrument`. Before `takeScreenshot`, advance `mainClock`, or the picture shows the screen before the last tap. `connectedDebugAndroidTest` uninstalls the app, and the pictures with it.
- A UI test that changes a screen's state also changes what the app would, such as the number of paragraphs. A crash showed only then.
- CI runs the UI tests on the managed device `pipeline` (API 34), so they must pass there as well as on your emulator.
- Right after the emulator had started, the first 57 Compose tests failed with "No compose hierarchies found", and all passed in a second run. Run them again before you look for a fault in the code. An emulator whose screen is asleep fails them all in the same way: run `adb shell svc power stayon true` and wake it first.
- The app opens on Home. A UI test of the list in the signed-in screens goes there with `openExpenses()`, finds its title with `listTitle` and the bar's buttons with `tab()`, because the bar and the tabs of the page say "Expenses" too (`androidTest/.../ui/Tabs.kt`).
- The managed device's image draws nothing, so its screenshots are black until `adb shell setprop debug.hwui.drawing_enabled true`.
- To read what TalkBack says on an emulator with a Play Store image, turn on "Display speech output" in TalkBack's settings. An instrumented test that holds a screen open must get `uiAutomation` with `FLAG_DONT_SUPPRESS_ACCESSIBILITY_SERVICES`, or TalkBack stops.
- A dialog is a window of its own, which a narrow `Box` does not make narrower. To test one, such as a panel from the bottom, set the screen's density before the activity starts (`screenWidth` in `androidTest/.../ui/ScreenWidth.kt`).
- UI tests run with animations off (`animationsDisabled` in `app/build.gradle.kts`). With them on, most changes of screen cost a test about 7 s on the API 34 emulator. When you run tests with `adb shell am instrument`, pass `--no-window-animation`.
- To test what comes back after Android ended the process, give a new ViewModel a copy of the `SavedStateHandle` and recreate the activity (see `SessionRouteTest`).
- ViewModel tests use a fake repository (`FakeExpenseRepository` for expenses, `FakeCollectionRepository(expenses)` for collections) and `runTest`, so delays take no real time. A ViewModel that uses `viewModelScope` also needs `Dispatchers.setMain`. Repository tests use `mockwebserver3`, and API tests extend `FakeServerTest`. Its server holds a request until an answer is queued, so a test can check what has happened while the app still waits. `FakeServerTest` gives a call 30 s, because the first call of a run can take seconds on a busy machine. Give a shorter limit only in a test whose call gets no answer.
- A UI test that types into a field shows its screen in `WithoutKeyboard`. The keyboard moves "Save" in its own time, which the tests do not wait for, so a tap missed the button now and then.
- Android's Keystore, Credential Manager and the Google ID library do not run in unit tests. Instrumented tests check them. Google ID tokens in tests are put together at run time, because the library refuses other texts and a written one could look like a leaked secret.
- In Compose UI tests, delays of the screen run on the test clock. Move it with `rule.mainClock.advanceTimeBy`. `Thread.sleep` does not move it, so a test that sleeps and then expects nothing to happen cannot fail.
- A ViewModel's own delay, such as before a search, is not on the Compose test clock: wait for its effect with `rule.waitUntil`.
- A UI test reads a text field as it is shown, so an amount field holds "₹3,000". `StoredExpenses` stores as the server does, raises `changes`, can lose answers and can change an expense as another phone would. Change it only after `waitForIdle()`, or the form has not read it yet. `StoredCollections` adds stored collections to it, with membership in the stored expenses.
- To check that something is seen when it appears, such as a problem, use `assertIsDisplayed()` without `performScrollTo()` first. Scrolling to it hid a message that was off the screen.
- Before a test calls the activity directly, such as for the back button, assert on what the last tap should show. Only the test's own finders wait for the screen to be drawn again.

## Keeping this file current

Before you call a change finished, compare it with this file and update it in the same pull request:

- **Commands, layout and testing:** add or correct them as the code grows, after checking that they work.
- **Mistakes:** if the owner corrects you, or something fails in a surprising way that could happen again, add a rule that prevents it, with the reason.
- **Old lines:** delete what is wrong, or what a test or tool now enforces. Stay under 150 lines.
- **Summary:** say what you changed here, or that nothing needed changing.

The full rules are in `../AGENTS.md`, under "Keeping the AGENTS.md files current".
