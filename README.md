# ADB Idea

ADB shortcuts for Android Studio, including support for projects opened from the Flutter root. This is a fork of [ADB Idea by Philippe Breault](https://github.com/pbreault/adb-idea).

**[Download the preview ZIP](https://github.com/erliangv/adb-idea/releases/download/v1.6.20.20261216/ADB-Idea-5f23a72.zip)** · [Release notes](https://github.com/erliangv/adb-idea/releases/tag/v1.6.20.20261216)

## Install

1. In Android Studio, open **Settings → Plugins** and choose **Install Plugin from Disk** from the gear menu.
2. Select the downloaded ZIP without extracting it. Restart the IDE if prompted.

This build keeps the original plugin ID, so it replaces an existing ADB Idea installation. The JetBrains Marketplace listing belongs to the upstream project and does not distribute this fork. This preview was tested with Android Studio 2026.3.1 RC 1.

## Use

- **Quick Operations Popup:** Ctrl+Shift+A on macOS; Ctrl+Alt+Shift+A on Windows/Linux.
- **Tools → Android → ADB Idea**, or search for `ADB` in **Find Actions**.

Use the menu to start, stop, restart, uninstall, or clear data for the selected app, and to manage its permissions. This fork also fixes the uninstall action on Android Studio 2026.3.1 and adds shortcuts to navigate to the resumed Android Activity and open the device's Developer Options.

### Flutter projects

Open the Flutter project root normally; you don't need to open `android/` as a separate project. The plugin uses the app ID from the Android model, a built variant, or an unambiguous Gradle declaration. If it can't determine a single app ID, it asks you to choose or enter one.

Starting an app that is already installed on the device does not require a local APK. Device-only actions, such as opening Developer Options, don't require an app ID.

License
=======

    Copyright 2017 Philippe Breault

    Licensed under the Apache License, Version 2.0 (the "License");
    you may not use this file except in compliance with the License.
    You may obtain a copy of the License at

       http://www.apache.org/licenses/LICENSE-2.0

    Unless required by applicable law or agreed to in writing, software
    distributed under the License is distributed on an "AS IS" BASIS,
    WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
    See the License for the specific language governing permissions and
    limitations under the License.
