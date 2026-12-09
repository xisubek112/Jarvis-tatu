# MARK LVIII — JARVIS Android

Android starter app with an Iron Man / JARVIS-inspired cyan Arc Reactor interface, text chat, Android speech-to-text, and Gemini generateContent integration.

## Build APK with GitHub Actions
1. Open the repository's **Actions** tab.
2. Select **Build MARK LVIII Android APK**.
3. Wait for the workflow to finish.
4. Download the **MARK-LVIII-debug-apk** artifact from the run page.
5. Extract the downloaded artifact ZIP and install app-debug.apk on Android.

## Configure
Launch the app and enter your Gemini API key and model name. The key is held only in screen memory and is not bundled in the APK. For a production app, move Gemini calls behind a secure backend proxy.

## Current prototype scope
Includes the HUD, chat UI, speech recognition input, and Gemini text generation. It does not yet port all desktop Mark-LVIII features, Gemini Live streaming audio, camera vision, persistent memory, or computer-control plugins. Those require dedicated Android implementations.

APK build workflow is configured in `.github/workflows/build-apk.yml`.


Build configuration updated for the GitHub-hosted Android SDK.


Latest mobile update: Save Settings stores the Gemini API key and model using Android Keystore-backed encrypted preferences. The API key field includes show/hide control.


## TUIT Agent backend
A FastAPI service lives in `backend/` and is configured by `render.yaml`. Deploy it from Render Blueprint, set `GEMINI_API_KEY`, then copy the service URL and generated `AGENT_API_TOKEN` into the Android app settings. The Android app supports chat through this backend and a user-selected Obsidian vault folder sync (Markdown files only).
