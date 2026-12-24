# spend-cairn-android

The Android app of [SpendCairn](https://github.com/RJ-4/spend-cairn), a personal expense tracker for users in India. A user logs in, records expenses, and sees what they really spent, separately from money they paid for others and expect back.

**Status:** no code yet. Instructions for building and running it will be added with the first version.

## What it does

- Lets the user log in with Google, then add, edit and review expenses
- Shows data from the [backend](https://github.com/RJ-4/spend-cairn-api), which makes all the decisions and calculates every total
- Stores no expenses on the phone

It needs Android 10 or later and an internet connection.

## Technology

Kotlin, Jetpack Compose, Credential Manager (Google login), Retrofit and OkHttp.

## Documents

- [Specification](https://github.com/RJ-4/spend-cairn/blob/main/docs/spec.md)
- [Technical design](https://github.com/RJ-4/spend-cairn/blob/main/docs/technical-design.md)
