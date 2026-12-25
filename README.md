<div align="center">

<img src="./.github/assets/logo.svg" alt="Mihon DS logo" title="Mihon DS logo" width="256"/>

# Mihon DS

### Dual-screen fork of Mihon
A fork of [Mihon](https://mihon.app) for devices with a second display, for foldables and for tablets. It installs next to the official app.

[![License of the source code: Apache-2.0](https://img.shields.io/badge/source_code-Apache--2.0-0877d2?labelColor=27303D)](/LICENSE)

*Requires Android 8.0 or higher.*

[Releases](https://github.com/mis0suppe/mihon-ds/releases) · [Changelog of the fork](./CHANGELOG-DS.md) · [Issues of the fork](https://github.com/mis0suppe/mihon-ds/issues)

</div>

## Updating from 0.1.x

**Create a backup first** (**More → Data and storage → Create backup**) and copy the file off the device. The update cannot be undone: going back means uninstalling the app, installing the old version and restoring that backup. The [changelog](./CHANGELOG-DS.md) lists what changes with the update.

## What the fork adds

### Second display
Switch on **Dual screen mode** during the onboarding, in the **More** tab or under **Settings → Dual screen**.

*   **Outside the reader:** manga details and settings open on the second display while the library stays on the main one. Each of the five tabs has a panel of its own: filters and categories, continue reading, reading statistics, downloads, sources.
*   **Reader controls:** touchpad, thumbnails of the pages, chapters, reading mode and settings.
*   **Companion page:** the page next to the one on the main display. In the long strip modes the strip continues on the second display.
*   **Position:** below, above, left or right of the main display. **Auto** assumes a second display below the main one and follows the way you hold the device. If your main display is the bottom one, choose **Above**.

### Foldables and tablets
*   **Two halves:** on an unfolded device manga details and the panels appear in a second half next to the app. Can be switched on for wide windows too, for example on a tablet in landscape.
*   **Two pages side by side** in the paged reading modes, clear of the hinge if the device reports it. Otherwise the gap can be set by hand.

### On any device
*   **Guided reading:** goes from panel to panel in the paged modes. The panels are found on the device by a bundled model. A second display or a second half shows a map of the page. Off by default. It can miss a panel or get the order wrong.
*   **Reader controls:** assign keys, buttons and controller axes to reader actions, for all modes or for each kind of mode.
*   **Progress from trackers:** optionally marks chapters as read that your tracker already counts. Off by default.
*   **No telemetry:** the released builds contain neither analytics nor crash reporting.

Everything else is Mihon. See [its website](https://mihon.app) for features and guides.

## Devices

The fork is made for these kinds of devices:
*   **Two displays:** AYN Thor, AYANEO Flip DS and similar handhelds, or a monitor.
*   **Foldables:** Microsoft Surface Duo and devices that fold like a book, such as the Galaxy Z Fold and Pixel Fold series.
*   **Tablets.**

0.21.3-ds.1 was tested on emulators with a simulated second display and a simulated fold, on Android 12L (API 32) and Android 16 (API 36). Android 8 to 10 (API 26 to 29) are untested, and Android 11, 12 and 13 to 15 (API 30, 31 and 33 to 35) were not run either. Reports from real devices are welcome.

**Known limit:** on devices whose main display is the bottom one, such as the RG DS, the AYANEO Pocket DS or the Retroid add-on, the position found by **Auto** is wrong. Choose **Settings → Dual screen → Position of the second display → Above** ([#19](https://github.com/mis0suppe/mihon-ds/issues/19)).

## Next to the official app

Mihon DS has its own package name (`app.mihon.ds`), its own library and its own settings. To take your library over from Mihon, create a backup there and restore it here.

Choose a storage folder of its own for Mihon DS. If you pick the folder of the official app, both apps work on the same downloads.

## Where to report a problem

This fork only looks after what it adds: the second display, two halves, two pages side by side, guided reading, reader controls, progress from trackers and its own updates.

1.  **Try the same thing in the official Mihon app.**
2.  **It happens there too:** it is not specific to the fork and is not fixed here. See Mihon's [troubleshooting guide](https://mihon.app/docs/guides/troubleshooting/) and [issues](https://github.com/mihonapp/mihon/issues), and report what you see in the official app, not in the fork.
3.  **It only happens in Mihon DS:** open an [issue here](https://github.com/mis0suppe/mihon-ds/issues).

Neither project helps with extensions or sources.

## Contributing

Pull requests for the features of the fork are welcome. For larger changes, please open an issue first. Changes to Mihon itself belong [upstream](https://github.com/mihonapp/mihon).

## Thanks

Mihon DS is built on [Mihon](https://github.com/mihonapp/mihon), and nearly all of the app is the work of its developers, contributors and translators. Thank you! If you want to support the app, support Mihon on [Patreon](https://patreon.com/mihon/membership) or [OpenCollective](https://opencollective.com/mihon/contribute).

Guided reading uses the [Manga Panel and Text Detector](https://huggingface.co/leoxs22/manga-panel-detector-yolo26n) by Leandro Narosky, trained on the [Manga109-s](https://huggingface.co/datasets/hal-utokyo/Manga109-s) dataset and based on Ultralytics YOLO26.

## Disclaimer

This is a fork of the [Mihon Open Source Project](https://github.com/mihonapp/mihon) and not affiliated with it. The developer(s) of this fork do not have any affiliation with the content providers available, and this application hosts zero content.

## License

The source code is licensed under Apache-2.0, see below. The bundled panel model (`app/src/main/assets/panel/`) is licensed under [AGPL-3.0](https://www.gnu.org/licenses/agpl-3.0.html), not under Apache-2.0.

**LICENCE-OPEN: terms of the app file as a whole, to be written after the licence check and before anything is published.**

<pre>
Copyright © 2015 Javier Tomás
Copyright © 2024 Mihon Open Source Project
Copyright © 2024 Mihon DS Contributors

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
</pre>
