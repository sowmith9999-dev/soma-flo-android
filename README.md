# Soma'flo for Android

Soma'flo is an offline-first personal assistant. Chat with an imported local model, keep notes and tasks on the device, and opt in to online research when you need current information.

## Current features

- Local chat through LiteRT-LM; model files are imported separately so the APK stays small.
- Device-local notes and tasks, with optional Android notifications for task reminders.
- Optional live research using Tavily Search and a selected OpenAI, Anthropic, or Google Gemini API.
- API keys encrypted with a key held in Android Keystore.
- Android CI builds a debug APK and publishes it as a workflow artifact.

## Run the app

Open this project in a recent Android Studio installation with Android SDK 36 and JDK 17, then run the `app` configuration. You can also build on a machine with Gradle 8.13 and Android SDK 36 installed:

```sh
gradle --no-daemon :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. GitHub Actions also builds and uploads it for pushes to `main`.

## Set up offline chat

1. Obtain a `.litertlm` model that is compatible with the LiteRT-LM Android runtime and your device.
2. In Soma'flo, choose **Import a .litertlm model** and select the downloaded file.
3. Wait for the model to load. Once ready, chat works without network access or cloud credentials.

Local models can be hundreds of megabytes or larger and require sufficient device memory and storage. Soma'flo copies the selected model into its private app storage; removing the app also removes that copy. Model download links and compatibility are not bundled into the initial app.

## Enable live research

In **Settings**, add:

- A Tavily Search API key for finding current sources.
- An API key for OpenAI, Anthropic, or Google Gemini, then select that provider.

Turn on **Live research** in the assistant before sending a research question. Soma'flo sends the question to Tavily, passes the returned excerpts to the selected AI provider, and includes source URLs in the response. Provider accounts, internet access, terms, and usage charges are separate from this app. Keep the switch off for device-only chat.

Keys are encrypted at rest using Android Keystore. Network requests are made only for live research; prompts, model files, notes, and tasks are not uploaded by the app. Protect your device and review each provider's retention policies before sending sensitive material.

## Reminders

Tasks and notes are stored in a local SQLite database. Task reminders use Android notifications and inexact alarms; allow notifications when prompted. Android battery and notification settings may delay or suppress reminders.
