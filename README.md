<div align="center">

<img src="./.github/assets/logo.svg" alt="Mihon DS logo" width="128">

# Mihon DS

**A fork of Mihon that puts your second screen to use.**<br>
Made for dual-screen handhelds, foldables and tablets.

[![Release](https://img.shields.io/github/v/release/mis0suppe/mihon-ds?style=for-the-badge&labelColor=062544&color=0058A0&label=Release&logo=github&logoColor=white)](https://github.com/mis0suppe/mihon-ds/releases)
[![Downloads](https://img.shields.io/github/downloads/mis0suppe/mihon-ds/total?style=for-the-badge&labelColor=062544&color=0058A0&label=Downloads)](https://github.com/mis0suppe/mihon-ds/releases)
[![Android 8.0+](https://img.shields.io/badge/Android-8.0+-0058A0?style=for-the-badge&labelColor=062544&logo=android&logoColor=white)](#get-started)
[![Source code: Apache-2.0](https://img.shields.io/badge/Source_code-Apache--2.0-0058A0?style=for-the-badge&labelColor=062544)](#license)

<a href="#get-started"><img src="./.github/assets/readme/ui/btn-download.svg" alt="Download" height="42"></a>&nbsp;
<a href="./CHANGELOG-DS.md"><img src="./.github/assets/readme/ui/btn-new.svg" alt="What is new" height="42"></a>&nbsp;
<a href="#need-help"><img src="./.github/assets/readme/ui/btn-help.svg" alt="Need help?" height="42"></a>

</div>

## Two displays

<p align="center"><img src="./.github/assets/readme/panels.webp" alt="Every tab has its own panel" width="640"></p>
<p align="center"><b>Every tab has its own panel</b><br>Your last title, the new chapters of the week, a calendar of what you read or your statistics on the second display, while the app stays on the first. Tap a manga and its page opens there, with all chapters.</p>

<details>
<summary><b>What the panels show</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

- **Library:** go on with the title you read last, or pick a recent one, one of a category or a random one. Search and filters are here too.
- **Updates:** a week with the chapters that came out and the titles that are expected, and your next chapter of each of them.
- **History:** a calendar with the covers of what you read. It also opens your statistics.
- **Browse:** search, your sources, your genres and the extensions.
- **More:** your statistics, and the download queue while there is one. It is grouped by title, and you can cancel single chapters or all of a title.

The tab bar is on the second display too. L and R change the tab.

</td>
</tr>
</table>
</details>

<p align="center"><img src="./.github/assets/readme/book.webp" alt="Turn it, and it is a book" width="640"></p>
<p align="center"><b>Turn it, and it is a book</b><br>Hold the device sideways: the app on the left, its panel on the right. In the reader you see two pages and turn both at once.</p>

<table>
<tr>
<td width="50%" align="center" valign="top"><img src="./.github/assets/readme/guided.webp" alt="Guided reading"><br><b>Guided reading</b><br>Panel after panel on one display, a map of the page on the other.</td>
<td width="50%" align="center" valign="top"><img src="./.github/assets/readme/strip.webp" alt="One strip, two displays"><br><b>One strip, two displays</b><br>Long strips continue where the first display ends.</td>
</tr>
<tr>
<td width="50%" align="center" valign="top"><img src="./.github/assets/readme/reader.webp" alt="Reader controls"><br><b>Reader controls</b><br>Thumbnails, touchpad and chapters, or the next page.</td>
<td width="50%" align="center" valign="top"><img src="./.github/assets/readme/duo.webp" alt="Dual-screen devices"><br><b>Dual-screen devices</b><br>One window over two displays, like on the Surface Duo. Nothing hides behind the hinge.</td>
</tr>
</table>

## One big screen

<p align="center"><img src="./.github/assets/readme/fold.webp" alt="Foldables" width="640"></p>
<p align="center"><b>Foldables</b><br>Unfold the device: details open next to your library, and you read two pages side by side.</p>

<p align="center"><img src="./.github/assets/readme/tablet.webp" alt="Tablets" width="640"></p>
<p align="center"><b>Tablets</b><br>Two halves and two pages in landscape too. Switch them on in the settings.</p>

<sub>Manga shown: "Give My Regards to Black Jack" by SHUHO SATO, used under the [terms of the rights holder](https://densho810.com/free/). These pictures are not covered by the license of this repository.</sub>

## Get started

<table>
<tr>
<td width="33%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/download.svg" alt="" width="72"><br><br><b>1. Download</b><br>Get <code>mihon-ds-&lt;version&gt;.apk</code> from the <a href="https://github.com/mis0suppe/mihon-ds/releases">releases</a> and install it.<br><br></td>
<td width="33%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/switch.svg" alt="" width="72"><br><br><b>2. Switch it on</b><br>Turn on <b>Dual screen mode</b> during the setup or in the <b>More</b> tab.<br><br></td>
<td width="33%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/upper.svg" alt="" width="72"><br><br><b>3. Tap the upper display</b><br>Android does not say which display is on top, so the app asks you once.<br><br></td>
</tr>
</table>

Foldables only need step 1, the rest starts when you unfold the device. On a tablet, turn on two halves and two pages under Settings → Dual screen.

> [!IMPORTANT]
> If you are updating from 0.1.x, **create a backup first** under More → Data and storage and copy the file off the device. You can't undo the update. Going back means uninstalling the app, installing the old version and restoring that backup.

<details>
<summary><b>More about updating from 0.1.x</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

- The first start can take a while because the library is migrated. Leave the app open until it is done.
- If you get a crash screen at the first start, don't uninstall the app. Your old library should still be there. [Open an issue](https://github.com/mis0suppe/mihon-ds/issues) instead.
- Extensions made for extension library 1.5 won't load until they get an update. Their entries stay in your library.

The full list of changes is in the [changelog](./CHANGELOG-DS.md).

</td>
</tr>
</table>
</details>
<details>
<summary><b>Which APK do I need?</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

- `mihon-ds-<version>.apk` works on every device.
- `arm64-v8a` is smaller and fits most current devices. `armeabi-v7a`, `x86` and `x86_64` are for other processors.
- `foss` installs as a separate app with its own library, so it can't update the other files.

</td>
</tr>
</table>
</details>
<details>
<summary><b>Settings and their defaults</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

Settings → Dual screen

- **Dual screen mode** turns the second display on. Off by default.
- **Two halves on a fold or hinge** is on, **Two halves in wide windows** (for tablets) is off.
- Under **Two pages side by side**, **On a fold or hinge** is on and **In wide windows** (for tablets) is off.
- **Guided reading** is off.

Button mapping is under Settings → Reader controls. **Sync progress from trackers** is under Settings → Tracking and off by default.

</td>
</tr>
</table>
</details>

## Other features

<table>
<tr>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/buttons.svg" alt="" width="64"><br><br><b>Button mapping</b><br>Map keys, controller buttons and sticks to reader actions, for all reading modes or per type. By default L1 and R1 turn the page.<br><br></td>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/guided.svg" alt="" width="64"><br><br><b>Guided reading</b><br>Also works on a single display. A small model finds the panels on your device. It sometimes misses one or gets the order wrong.<br><br></td>
</tr>
<tr>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/progress.svg" alt="" width="64"><br><br><b>Tracker progress</b><br>Can mark chapters as read that your tracker already counts.<br><br></td>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/quiet.svg" alt="" width="64"><br><br><b>No telemetry</b><br>Released builds have no analytics and no crash reporting.<br><br></td>
</tr>
</table>

Everything else comes from Mihon. Its [website](https://mihon.app) has the guides.

## Devices

<table>
<tr>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/handheld.svg" alt="" width="64"><br><br><b>Dual-screen handhelds</b><br>AYN Thor, Anbernic RG DS, AYANEO Pocket DS, Retroid Pocket Duo<br><br></td>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/addon.svg" alt="" width="64"><br><br><b>External displays</b><br>Retroid Dual Screen Add-on or a monitor<br><br></td>
</tr>
<tr>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/fold.svg" alt="" width="64"><br><br><b>Foldables</b><br>Galaxy Z Fold series, Pixel Fold series, Surface Duo<br><br></td>
<td width="50%" align="center" valign="top"><br><img src="./.github/assets/readme/ui/tablet.svg" alt="" width="64"><br><br><b>Tablets</b><br>In landscape<br><br></td>
</tr>
</table>

These are the devices the fork is made for. If something is broken on your device, please [open an issue](https://github.com/mis0suppe/mihon-ds/issues).

## Using it next to Mihon

Mihon DS installs as a separate app (`app.mihon.ds`) with its own library and settings, so you can keep Mihon. To copy your library over, create a backup in Mihon and restore it in Mihon DS. Both are under More → Data and storage.

Pick a different storage folder than the one Mihon uses. Otherwise both apps work on the same downloads.

## Need help?

<details>
<summary><b>The second display stays empty</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

Turn on **Dual screen mode** under Settings → Dual screen. If you have more than one extra display connected, choose the right one under **Display to use**.

</td>
</tr>
</table>
</details>
<details>
<summary><b>Pages or strips continue in the wrong order</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

Tap **Ask which display is on top** under Settings → Dual screen and answer again. With a monitor, set **Position of the second display** by hand.

</td>
</tr>
</table>
</details>
<details>
<summary><b>The second display is upside down</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

Turn on **Turn content by 180°** under Settings → Dual screen.

</td>
</tr>
</table>
</details>
<details>
<summary><b>The wrong pages are shown together</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

Turn on **First page alone** under Settings → Dual screen. It moves the pairs by one page.

</td>
</tr>
</table>
</details>
<details>
<summary><b>Part of the page is hidden behind the hinge</b></summary>
<table>
<tr></tr>
<tr>
<td width="2000">

Check that **Measure the hinge** is on under Settings → Dual screen. If your device does not report its hinge, turn it off and set **Gap between the halves** by hand.

</td>
</tr>
</table>
</details>

If that does not help, try the same thing in the official Mihon app. When it happens there too, it is a Mihon issue and I can't fix it here. Have a look at their [troubleshooting guide](https://mihon.app/docs/guides/troubleshooting/) and [issues](https://github.com/mihonapp/mihon/issues), and only report it there if you see it in the official app.

When it only happens in Mihon DS, [open an issue here](https://github.com/mis0suppe/mihon-ds/issues). For crashes, attach the file from More → Settings → Advanced → Share crash logs. Read through it first, it can contain names of titles and sources.

Neither project gives support for extensions or sources.

## Contributing

Ideas and pull requests for the features of this fork are welcome. Please open an issue first if it is a bigger change. Anything about Mihon itself belongs [upstream](https://github.com/mihonapp/mihon), see the [contributing guide](./CONTRIBUTING.md).

## Thanks

Almost everything in this app was made by the developers, contributors and translators of [Mihon](https://github.com/mihonapp/mihon). If you want to support the app, support them on [Patreon](https://patreon.com/mihon/membership) or [OpenCollective](https://opencollective.com/mihon/contribute).

Guided reading uses the [Manga Panel and Text Detector](https://huggingface.co/leoxs22/manga-panel-detector-yolo26n) by Leandro Narosky, trained on the [Manga109-s](https://huggingface.co/datasets/hal-utokyo/Manga109-s) dataset and based on Ultralytics YOLO26.

## Disclaimer

This is a fork of the [Mihon Open Source Project](https://github.com/mihonapp/mihon) and not affiliated with it. The developer(s) of this fork do not have any affiliation with the content providers available, and this application hosts zero content.

## License

**Source code:** Apache-2.0, see below. The bundled panel model (`app/src/main/assets/panel/`) is not part of it. It is licensed under [AGPL-3.0](LICENSE-AGPL-3.0).

**App file (APK):** offered as a whole under [AGPL-3.0](LICENSE-AGPL-3.0), because it contains the panel model. Third-party parts keep their own licenses. The app lists them under More → About → Open source licenses.

**Source of the builds:** each [release](https://github.com/mis0suppe/mihon-ds/releases) links the source code it was built from. The panel model is an unchanged copy, its author publishes it together with the original weights at [this revision](https://huggingface.co/leoxs22/manga-panel-detector-yolo26n/tree/40a2854663d537563cfb95c370288a84c6505b9a). It was trained with the code of [Ultralytics](https://github.com/ultralytics/ultralytics). The [image decoder](https://github.com/mihonapp/image-decoder/tree/e03b81e18a) contains libheif and libde265 (LGPL-3.0-or-later).

**Pictures:** the manga pages and covers in `.github/assets/readme/` and in the store pictures (`fastlane/`) belong to SHUHO SATO and are under neither of these licenses. The [terms of the rights holder](https://densho810.com/free/) apply to them.

<details>
<summary>Copyright notice of the source code</summary>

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

</details>
