# Carlos

Carlos is a small Android assistant that runs on your phone and talks directly to the Gemini Interactions API (`gemini-3.8-flash`). It has no application server, subscription, or cloud database. Chat history stays in memory on the device and is sent with `store=false`; your messages and API key go directly to Google when you use Gemini.

## Get the APK

The GitHub Actions workflow builds a debug APK for pull requests and manual runs. Open the successful workflow run, download the `carlos-debug-apk` artifact, unzip it, and install `app-debug.apk` on your Android phone. If Android asks, allow installation from the app you used to download the APK.

The app supports Android 6.0 (API 23) and later, including the Samsung Galaxy A04e.

## Connect your Gemini API key

1. Create an API key in [Google AI Studio](https://aistudio.google.com/apikey).
2. Open Carlos, paste the key into **Chave da API Gemini**, and tap **Salvar chave**.
3. Type a message and tap **Enviar**, or tap **Falar** and speak in Portuguese. Carlos reads replies aloud using the phone's text-to-speech engine. Use **Apagar chave** to remove the locally stored key.

The first voice message requests microphone permission. Speech recognition uses the voice service installed on the phone and asks it to prefer offline recognition; offline availability depends on the installed service and downloaded language data. Spoken replies use the phone's text-to-speech engine.

If Gemini is temporarily overloaded, Carlos automatically retries a request up to two times before showing an error.

The key is encrypted with Android Keystore before it is saved on your phone. The app does not include a key in its source code or APK.

Google may offer free Gemini API usage subject to changing model availability, quotas, and terms. Free use is not guaranteed; check the current limits in Google AI Studio. If your account exceeds its free quota or has billing enabled, Google may charge for API use. GitHub Actions provides the build artifact subject to GitHub's usage and retention limits.

## Build locally

Open the project in Android Studio (with Android SDK 35 installed), or use Gradle 8.9 and run:

```shell
gradle :app:assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/app-debug.apk`.
