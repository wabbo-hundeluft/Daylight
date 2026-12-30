# Daylight for Android

**Language:** [English](README.md) · [Deutsch](README.de.md)

[![Download Daylight](https://img.shields.io/badge/Download-Daylight-ECC00F?style=for-the-badge&logo=android&logoColor=black)](https://github.com/wabbo-hundeluft/Daylight/releases/latest)

Daylight creates dynamic wallpapers from your own images. Build a collection, choose how each image is cropped, and let it change throughout the day. The app works offline.

## Screenshots

| Home | Collection | Active wallpaper |
|:--:|:--:|:--:|
| ![Daylight home screen](docs/screenshots/home.png) | ![Wallpaper collection](docs/screenshots/collection.png) | ![Active wallpaper and next-change timer](docs/screenshots/active-wallpaper.png) |

## Install and set a wallpaper

1. Download the signed APK from the [latest release](https://github.com/wabbo-hundeluft/Daylight/releases/latest) and install it on Android 10 or later.
2. Import a dynamic HEIC or HEIF image from your device.
3. Preview its schedule, then tap **Set wallpaper**.
4. For wallpapers based on the sun, allow approximate location or choose a nearby city.
5. In Android's wallpaper preview, drag the image and use two fingers to zoom. Confirm to apply it.

Use **Change wallpaper** to browse your collection. Hold an item to remove it. Daylight keeps imported images on the device so it can render the selected crop from the original resolution. Reimport images added with versions before 1.5.1 to enable original-resolution cropping.

## Automatic updates

Daylight checks the public GitHub repository once each time the app comes to the foreground. Android schedules a separate daily check in the background. When a newer stable release is available, tap **New version available** and **Download update**. On the first installation through Daylight, Android may ask you to allow installs from this app. Return to Daylight and tap the download action again to continue with the already downloaded APK. Android asks you to confirm each installation.

## Build

Use JDK 17 and Android SDK Platform 35. The project uses Gradle 8.11.1.

```sh
./gradlew testDebugUnitTest assembleDebug
./gradlew assembleRelease
./gradlew connectedDebugAndroidTest
```

The connected device test requires an Android device. Release builds need your own signing key. Never commit a private signing key. See [native decoder build notes](native/README.md) for the HEVC tile decoder and its LGPL license.

## Features

- Dynamic wallpapers that change with time, sunlight, or Android appearance
- Personal wallpaper collection with an in-app countdown to the next change
- Crop and zoom controls in Android's wallpaper preview
- HEIC and HEIF import, including supported large tiled images up to 10,240 pixels per side
- Offline use, with optional GitHub release checks

## License

Daylight’s original source code is licensed under the [Apache License 2.0](LICENSE). Third-party components retain their own licenses. In particular, the bundled FFmpeg-based HEVC decoder is covered by the LGPL 2.1 or later. See the [native decoder notes](native/README.md) and notices in `src/main/assets` for details.
