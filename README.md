# Nemu Full Game Client Android v0.3.0

Nemu 0.3.0 begins the Custom Voxel Engine track. It adds an independent, experimental 3D block-world runtime rendered with Android OpenGL ES 2.0. It is a standalone Nemu world; it is not the Minecraft Bedrock engine and does not claim Bedrock world, add-on, account, or server compatibility.

## Included in 0.3.0

- Android application shell with Home, World, Packs, and Settings tabs.
- Custom voxel world (24 × 12 × 24 block grid) with generated terrain and simple trees.
- OpenGL ES 2.0 renderer with depth testing, perspective camera, face visibility culling, and block-face shading.
- Touch-drag camera look.
- On-screen directional movement controls.
- Break and place block actions using a short camera raycast.
- Local world persistence using app-private SharedPreferences storage.
- Reset-world control.
- Existing resource-pack file import, listing, deletion, and Android intent handoff retained as a separate utility.
- Optional launch shortcut for the separately installed Minecraft Bedrock app.

## Current limitations

- This is an early voxel-engine prototype, not a feature-complete game.
- No multiplayer, Bedrock protocol session, Microsoft/Xbox authentication, Minecraft world import/export, entity AI, inventory, crafting, lighting engine, or survival simulation yet.
- Imported `.mcpack` / `.mcaddon` files remain organized by Nemu; the custom voxel renderer does not load Minecraft resource packs.
- The engine uses OpenGL ES 2.0 for broad Android compatibility. There is no Vulkan/OpenGL selector.
- The engine is not based on, and does not redistribute, Minecraft's proprietary runtime or assets.

## Build

Open the project in Android Studio with JDK 17 and Android SDK 35, sync Gradle, then run the `app` configuration on an Android device with OpenGL ES 2.0 support.

## Build APK from an Android phone with GitHub Actions

The included `.github/workflows/android-apk.yml` builds a debug APK on GitHub-hosted Ubuntu with Java 17 and Gradle 8.9; no Android SDK or Gradle installation is needed on the phone.

1. Extract this ZIP on the Android phone.
2. Create a GitHub repository in a browser.
3. Upload the extracted project contents to the repository root, including the hidden `.github` folder.
4. Open the repository's **Actions** tab and select **Build Nemu Client APK**.
5. Tap **Run workflow** and wait for the run to finish.
6. Open the completed run's **Artifacts** section and download `NemuClient-v0.3.0-debug-apk`.
7. Extract the artifact ZIP and install `app-debug.apk`.

The artifact is a debug build for testing, not a Play Store release. A successful APK build has not yet been confirmed; the GitHub Actions run must complete successfully.
