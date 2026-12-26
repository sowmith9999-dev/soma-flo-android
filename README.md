# Soma'flo for Android

Soma'flo is an offline-first personal assistant. Chat with an imported local model, keep notes and tasks on the device, and opt in to online research when you need current information.

## Current features

- Local chat through LiteRT-LM with Gemma 4 E2B bundled in the dedicated APK build.
- Device-local notes and tasks, with optional Android notifications for task reminders.
- Optional live research using Tavily Search and a selected OpenAI, Anthropic, or Google Gemini API.
- API keys encrypted with a key held in Android Keystore.
- Android CI builds a debug APK and publishes it as a workflow artifact.

## Run the app

Open this project in a recent Android Studio installation with Android SDK 36 and JDK 17, then run the `app` configuration. You can also build on a machine with Gradle 8.13 and Android SDK 36 installed:

```sh
gradle --no-daemon :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`. Push and pull-request checks build an unbundled development APK. To build the installable APK with its model:

1. Accept the [Gemma terms](https://huggingface.co/litert-community/gemma-4-E2B-it-litert-lm) on the Hugging Face account that will download the model.
2. Create a Hugging Face access token with permission to download that model.
3. In the repository's **Settings → Secrets and variables → Actions**, add a repository secret named `HF_TOKEN`. Do not commit the token or model file.
4. In **Actions → Android build → Run workflow**, manually run the workflow on `main`. It downloads the licensed `.litertlm` file for the build, checks that it is present, and uploads the `somaflo-bundled-apk` artifact.

The model is intentionally fetched during CI rather than committed to Git. Only the bundled workflow artifact contains the model; push/PR build artifacts, when produced, are unbundled development APKs.

## Set up offline chat

The bundled APK copies its local Gemma model into private app storage on first launch and loads it for offline chat. The first launch needs enough free space to keep both the installed APK and the private model copy. For an unbundled development build, import a compatible `.litertlm` model from the chat screen.

This is a large install: the APK contains the full Gemma model, and first launch also copies it into private app storage. Make sure the device has ample free storage and enough memory for the model. Removing the app also removes its private model copy. The Gemma model is subject to its own terms; users should review and accept those terms before installing or using a build containing it.

## Enable live research

In **Settings**, add:

- A Tavily Search API key for finding current sources.
- An API key for OpenAI, Anthropic, or Google Gemini, then select that provider.

Turn on **Live research** in the assistant before sending a research question. Soma'flo sends the question to Tavily, passes the returned excerpts to the selected AI provider, and includes source URLs in the response. Provider accounts, internet access, terms, and usage charges are separate from this app. Keep the switch off for device-only chat.

Keys are encrypted at rest using Android Keystore. Network requests are made only for live research; prompts, model files, notes, and tasks are not uploaded by the app. Protect your device and review each provider's retention policies before sending sensitive material.

## Reminders

Tasks and notes are stored in a local SQLite database. Task reminders use Android notifications and inexact alarms; allow notifications when prompted. Android battery and notification settings may delay or suppress reminders.
