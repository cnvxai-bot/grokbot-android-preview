# Grok Bot Android Preview

Standalone Android application recreating the Grok Bot 0.18 chat experience
with Kotlin and Jetpack Compose. This project has no dependency on the desktop
repository or external services.

## Open and run

1. Extract the ZIP archive.
2. Open the extracted `GrokBotAndroid` directory in Android Studio.
3. Allow Gradle sync and install Android SDK 35 if prompted.
4. Run the `app` configuration on an emulator or Android device.

The project uses Android Gradle Plugin 8.7.3, Kotlin 2.0.21, `minSdk 26`, and
`compileSdk 35`. To build from an environment with Gradle and the Android SDK
installed, run:

```sh
gradle :app:assembleDebug
```

Conversation history, agent names and descriptions, and the profile name are
stored locally using Android preferences. Replies, plugins, and computer
controls are mock interactions and do not connect to external services.
