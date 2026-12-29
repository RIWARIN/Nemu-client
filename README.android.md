# Nemu Client Android v0.2.1

A focused Minecraft Bedrock companion launcher for Android.

## UI scope
- Home
- Resource Packs
- Settings

Removed entirely from the app UI and source screens:
- HUD Editor / Custom HUD
- Chunk LOD
- Particle Optimization
- Memory Optimization controls
- Vulkan / OpenGL selector
- FPS Monitor

The Home page retains only basic device total/available RAM as informational device overview, not a memory optimization feature.

## Implemented
- Detect and launch the installed Minecraft Bedrock app.
- Import files via Android Storage Access Framework.
- Store imported files in Nemu's private app storage.
- List, delete, and share/open imported pack files via Android intent.
- Dark navy/cyan custom UI with three-tab navigation.

## Platform notes
Nemu is a companion launcher, not a replacement Minecraft client. It does not patch or inject into Minecraft, access its private data, force graphics APIs, or alter the rendering engine. Pack handoff depends on Android's registered handlers and Minecraft import support.

## Build
Open in Android Studio with JDK 17 and Android SDK 35, sync Gradle, then run `app` on an Android device.

## Build APK from an Android phone (GitHub Actions)

This project includes `.github/workflows/android-apk.yml`. It builds a debug APK on GitHub-hosted Ubuntu with Java 17 and Gradle 8.9; no Android SDK or Gradle installation is needed on the phone.

1. Extract this ZIP on your phone.
2. Create a GitHub repository in your browser.
3. Upload the extracted project files and folders to the repository root (including the hidden `.github` folder).
4. Open the repository's **Actions** tab and select **Build Nemu Client APK**.
5. Tap **Run workflow** and wait for the run to finish successfully.
6. Open the completed run, find **Artifacts**, and download `NemuClient-v0.2.1-debug-apk`.
7. Extract the artifact ZIP; install `app-debug.apk` on the Android phone.

The artifact is a debug build for testing, not a Play Store release. The workflow has not been executed from this source package yet; successful compilation must be confirmed by a green GitHub Actions run.
