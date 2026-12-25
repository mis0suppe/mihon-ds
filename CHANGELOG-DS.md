# Changelog of Mihon DS

What this fork changes compared to Mihon. Changes in Mihon itself are in [CHANGELOG.md](./CHANGELOG.md).

A version like `0.21.3-ds.1` is the first release of the fork on Mihon 0.21.3. Before that, the fork had its own numbers (0.1.x).

## [v0.21.3-ds.1] - Unreleased

The fork was rebuilt on Mihon 0.21.3. The last nightly, 0.1.6, was based on Mihon 0.19.4, the last release, 0.1.1, on 0.19.3.

### Before you update from 0.1.x
- **Create a backup first** (More → Data and storage → Create backup) and copy the file off the device. The update cannot be undone. To go back, uninstall the app, install the old version and restore the backup you made before the update.
- The first start can take a while. Do not close the app while it migrates.
- If the app shows a crash screen at the first start, do not uninstall it. The old library should still be there. Please open an issue.

### Added
- A panel for each of the five tabs on the second display: filters and categories of the library and of the updates, continue reading, new chapters, reading statistics, downloads, search and sources
- Position of the second display: Auto, Below, Above, Left or Right
- The app asks once which display is on top, so that Auto is right on devices whose main display is the bottom one
- The app in two halves on an unfolded device, and optionally in wide windows
- Guided reading with a map of the panels in the second half of the window
- A list of the chapters and a button that dims the display, in the reader controls on the second display

New if you come from a release (0.1.0 or 0.1.1), known from the nightlies:
- Two pages side by side on foldables
- Guided reading from panel to panel
- Reader controls: own keys, buttons and controller axes
- Scroll speed of the touchpad on the second display
- Marking chapters as read that a tracker already counts

### Changed
- New app icon
- Two halves are on by default on a fold or hinge. Switch them off under Settings → Dual screen → Two halves on a fold or hinge
- Two pages in a wide window without a fold are a switch of their own now. If you used that, switch on Settings → Dual screen → In wide windows once
- The companion page is opened in the reader and is remembered until you close the reader
- Komga, Kavita and Suwayomi are synced the way Mihon does it. 0.1.6 had rules of its own
- Library entries that exist twice are merged during the update (from Mihon)

### Removed
- "Always show Companion Dashboard". The panels of the tabs replace the dashboard
- The two switches that turned two pages off automatically. "On a fold or hinge" stays, and the app no longer changes your settings
- Firebase Analytics and Crashlytics. The builds of 0.1.x contained them, the released builds no longer do

### Fixed
- Two pages side by side no longer switch themselves off ([#17](https://github.com/mis0suppe/mihon-ds/issues/17))
- The background colour and the colour filter of the reader apply to the second display ([#11](https://github.com/mis0suppe/mihon-ds/issues/11))
- The order of panels in guided reading has new rules ([#13](https://github.com/mis0suppe/mihon-ds/issues/13))
- Pages and strips continue in the right order when the main display is the bottom one, once you have answered which display is on top. Tested with a simulated display only ([#19](https://github.com/mis0suppe/mihon-ds/issues/19))
- A device that unfolds flat shows two pages. Tested with a simulated fold only ([#16](https://github.com/mis0suppe/mihon-ds/issues/16))

### Known limits
- Extensions made for extension library 1.5 are not loaded until they are updated. Their entries stay in the library
- Guided reading can miss a panel or get the order wrong. It works in the paged modes only
- Restoring a 0.1.x backup instead of updating: the settings of the second display have to be chosen again and extensions trusted again. Kitsu scores may show half of their value, and categories with the same position may be merged

### Tested
- On emulators with a simulated second display and a simulated fold, on Android 12L (API 32) and Android 16 (API 36)
- The update from 0.1.2 and 0.1.6 with generated libraries. The update from 0.1.0 and 0.1.1 was not run in the app
- Not tested: Android 8 to 10 (API 26 to 29). Android 11, 12 and 13 to 15 (API 30, 31 and 33 to 35) were not run either

### Other
- The donation request of Mihon's developer is not shown, because it does not speak for this fork. You can still support Mihon under More → Support Us
- The model that finds the panels is by Leandro Narosky, trained on the Manga109-s dataset, and licensed under AGPL-3.0
- The app file as a whole is offered under [AGPL-3.0](LICENSE-AGPL-3.0), because it contains this model. The source code stays under Apache-2.0, third-party parts keep their own licenses
- The list of licenses in the app names the license of three libraries that had none, and of libheif and libde265

## Older versions

0.1.0 to 0.1.6 have no changelog here. See the [releases](https://github.com/mis0suppe/mihon-ds/releases) and tags.

[v0.21.3-ds.1]: https://github.com/mis0suppe/mihon-ds/releases/tag/v0.21.3-ds.1
