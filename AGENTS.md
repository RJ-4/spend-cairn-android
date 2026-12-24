# AGENTS.md

Instructions for coding agents working on `spend-cairn-android`, the Android app of SpendCairn: Kotlin, Jetpack Compose, Credential Manager, Retrofit and OkHttp.

**Read [`../AGENTS.md`](https://github.com/RJ-4/spend-cairn/blob/main/AGENTS.md) first.** It has the rules for all SpendCairn repositories: how we work, approval before commits, privacy, and how to keep these files current. This repository is normally cloned inside `spend-cairn`, so the shared documents are in `../docs/`. If they are not there, use the link.

## Status and layout

No code yet. The planned structure is in section 9 of the design. Replace this section with the real layout when the first code is added.

## Commands

None yet. Add the commands to build, install, run all tests and run one test with the first code.

## Rules for this code

Section 9 of the design explains these.

- **Structure:** a Compose UI and a ViewModel per screen. ViewModels get data from repositories, which call the API.
- **No expenses on the phone:** no local database or cache of them (APP-4).
- **Totals come from the server.** The app may repeat the server's checks for quick feedback, but it does not calculate totals.
- **Amounts:** convert text to paise without floating-point numbers. Show Indian digit grouping, and hide paise when they are zero (MON-9).
- **No secrets in the APK.** Anyone can open it and read it. The session token is stored encrypted and left out of phone backups.
- **Unknown fields** in server responses are ignored, so the server can add new ones.
- **After a save, edit or delete,** reload the home, list and analysis data.

## Design

- `../designs/final/README.md` has the rules for colours, type and shapes, and lists what is not designed yet. The pictures are in `../designs/final/screens/`.
- If a picture and the specification disagree about what the app does, the specification wins.
- Every screen must work in light and dark mode, with larger text and with TalkBack. Colour is never the only signal (UX-1, UX-2).

## Testing

- Unit tests for ViewModels and for converting and showing amounts.
- UI tests for adding, editing and filtering expenses.

## Keeping this file current

Before you call a change finished, compare it with this file and update it in the same pull request:

- **Commands, layout and testing:** add or correct them as the code grows, after checking that they work.
- **Mistakes:** if the owner corrects you, or something fails in a surprising way that could happen again, add a rule that prevents it, with the reason.
- **Old lines:** delete what is wrong, or what a test or tool now enforces. Stay under 150 lines.
- **Summary:** say what you changed here, or that nothing needed changing.

The full rules are in `../AGENTS.md`, under "Keeping the AGENTS.md files current".
