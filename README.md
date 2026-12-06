# PocketRelic

Play OUYA and Windows Phone games on a modern Android phone. (This project was called PocketOuya,
then PocketMicro, until December 2026.)

> PocketRelic is an independent fan project. It is not affiliated with, endorsed by or connected
> to OUYA, Razer, Microsoft or any game publisher. "OUYA" and "Windows Phone" are trademarks of
> their respective owners, used here only to say which games the app works with. **No games are
> included.** Use it only with game files you are entitled to use. PocketRelic never unlocks paid
> content: games' own purchase checks are always left unchanged.

The OUYA ran Android 4.1, so its games are ordinary Android apps, but current Android versions
refuse to install apps built for anything that old, and many of those games no longer start on a
modern phone. PocketRelic converts a game's original `.apk` so it installs and runs:

1. **Add game** and pick the game's original, complete `.apk`.
2. PocketRelic raises the app's target Android version, applies any known compatibility repairs,
   optionally adds on-screen controls, and re-signs it.
3. Android installs the converted copy and it appears in PocketRelic's library.

**Download:** stable versions are on the [releases page](../../releases), each as two APKs:
`PocketRelic-<version>.apk` for OUYA games, and `PocketRelic-WindowsPhone-<version>.apk`, the same
app with Windows Phone support added (either installs over the other). The newest untested build
is always the [latest](../../releases/tag/latest) pre-release. What changed in each version is in
[CHANGELOG.md](CHANGELOG.md).

## Getting started

**1. Install.** There are two builds; install one:
- **PocketRelic** (the [latest release](../../releases/tag/latest), or GitHub **Actions** →
  *Android APK* → artifact `PocketRelic-apk`) for OUYA games.
- **PocketRelic Windows Phone edition** (artifact `PocketRelic-WindowsPhone-apk`): everything
  above plus Windows Phone 7/8 games. It's bigger. Either one installs over the other.

**2. Add an OUYA game.** Copy the game's original, complete `.apk` to your phone, open **MANAGE →
Add game** and choose it. Pick the options you want (on-screen controls, cheat menu and so on),
then let Android install the converted copy. The first time, Android asks you to allow PocketRelic
to install apps.

<img src="docs/screenshots/2-manage.png" width="300" alt="MANAGE, with Add game and the Windows Phone options">

**3. Play.** Games appear under **PLAY**: OUYA games, and Windows Phone games with a blue
*Windows Phone* badge (and their achievements, if they have any). Tap one to play. A Bluetooth
controller works best; see *Controls* below for the on-screen pad.

<img src="docs/screenshots/1-play.png" width="300" alt="PLAY with OUYA and Windows Phone games">

**4. Game options.** Long-press an OUYA game for **App info**, **Uninstall**, the beta
**GameMaker engine**, **Capture log + export APK** (for bug reports), **Add OBB data file**,
**Export APK**, and **Back up saves** / **Restore saves**.

**Moving saves to another phone.** Long-press the game, choose **Back up saves** and save the
`.zip` somewhere you can reach from the other phone (Google Drive, a USB cable, and so on). On the
other phone, add the same game, then long-press it and choose **Restore
saves** with that `.zip`. Restoring replaces the game's current saves. Games added before save
backups existed need adding again from their original `.apk` first; adding it again keeps its saves.

<img src="docs/screenshots/3-game-options.png" width="400" alt="An OUYA game's options">

**5. Store (optional).** **DISCOVER** browses an OUYA community server; downloads go through the
same conversion.

Turn the phone sideways for the console-style layout, which a controller can drive:

<img src="docs/screenshots/5-play-landscape.png" width="600" alt="PLAY in landscape">

## Windows Phone games (Windows Phone edition)

The Windows Phone edition runs Windows Phone 7 and 8 games with the
[WPR](https://github.com/Bubbleshum/WPR) runtime built in. XNA games work best; Silverlight games
are partial; Unity and WP8 C++ games aren't supported yet. Only `.xap` files that aren't
copy-protected can be installed (not `.appx`, and not encrypted Store packages).

1. Copy the game's `.xap` to your phone.
2. Open **MANAGE → Add Windows Phone game** and choose it. WPR prepares the game, then it appears
   under **PLAY** with its tile and a *Windows Phone* badge.
3. Tap it to play. In the game, the **☰** button at the top left has **Back** (the phone's Back
   button, for gesture navigation) and **Quit** (tap twice), which lets the game close properly.
4. Long-press the game for **Play with logging**, **Achievements**, **Export Windows Phone logs**,
   **Back up saves** / **Restore saves** (a `.zip` you can move to another phone; achievements
   aren't included) and **Remove** (which also deletes its saves). **MANAGE → Windows Phone achievements** lists
   every game's unlocks and gamerscore.
5. If a game doesn't start, run it once with **Play with logging**, then **Export Windows Phone
   logs**: the `.zip` has everything needed for a bug report.

<img src="docs/screenshots/4-windows-phone-options.png" width="400" alt="A Windows Phone game's options">

More detail: [Windows Phone edition](winphone/README.md).

*The screenshots were rendered from the app's own code off-device; every game in them is a
made-up placeholder, not a real title.*

## Games confirmed working

See [docs/compatibility.md](docs/compatibility.md): every game confirmed on a real phone, for both
editions. Games not listed may work too; they just haven't been tested yet.

## Requirements and limits

- OUYA games are 32-bit ARM. Your phone must still run 32-bit apps (for example the Snapdragon
  8 Gen 2 in the Galaxy S23); some newer 64-bit-only phones cannot.
- Compatibility differs per game. Many start and play; others need repairs that don't exist yet.
  Games that depend on the closed OUYA store or account servers may not work.
- If the original, unconverted game is installed, uninstall it first: the signatures differ.
  Back up any saves before uninstalling.
- [Shizuku](https://shizuku.rikka.app/) is optional. It enables the virtual controller, game
  installs without prompts and live log capture. Saving a game's log for a problem report does
  not need it.

## Controls

A physical Bluetooth controller works best. Converted games can also get an on-screen pad laid
out like the OUYA controller: two analogue sticks, d-pad, O/U/Y/A, L1/L2, R1/R2 and Menu.
Press your phone's **Back** button in the game for PocketRelic's menu, which slides out from
the left: **Hide touch controls** removes everything PocketRelic draws over the game (the game
remembers it), **Back (to the game)** sends Back to the game itself, **Quit game** closes it, and **Input mode** chooses
how the pad reaches the game. A controller's own B or Back button still goes straight to the game.
To start a game with nothing over it, tick **Start with the touch controls hidden** when converting.

Input modes:

- **Auto** uses the game engine's own input route where PocketRelic knows one (OUYA Unity,
  GameMaker, Unreal Engine 3, Adobe AIR, Marmalade), otherwise the virtual controller.
- **Virtual controller (Shizuku)** creates a real Android controller named "OUYA Game Controller",
  so games that only accept a physical device see one. See [details](docs/virtual-controller.md).
- **Android gamepad** and **Keyboard** send gamepad or keyboard events inside the game.

More: [touch controls](docs/touch-controls.md).

## Other features

- **Store:** browse and download games from an OUYA community server. The default is
  [ouya.cweiske.de](http://ouya.cweiske.de), run by Christian Weiske with his open-source
  [stouyapi](https://github.com/cweiske/stouyapi). PocketRelic is not affiliated with it.
  Downloads go through the normal conversion. See [store](docs/store.md).
- **APK compatibility doctor:** scans an APK against your phone, lists known fixes and open
  issues, and can prepare a repaired copy. See [doctor](docs/apk-doctor.md).
- **Startup repairs:** fixes for specific engine builds (Unity, Marmalade, Adobe AIR and others)
  that crash on modern Android, matched by exact library fingerprints rather than game names.
  See [native runtime repair](docs/native-runtime-repair.md) and
  [shared compatibility rules](docs/shared-compatibility-rules.md).
- **Logs:** every converted game keeps its own log, which **Save game log** (long-press the game)
  saves with no Shizuku: its last three runs, how Android says it ended (with the crash trace for a
  native crash or a freeze) and what is still in Android's log buffer. Also a global game log with
  full export, and live crash capture through Shizuku or from a bug-report file. Nothing is uploaded. See [global log](docs/global-game-log.md) and
  [crash capture](docs/crash-capture.md).
- **Export APK:** long-press a converted game and choose **Export APK** to save its converted
  `.apk` as a file, with no Shizuku. It installs by itself, without PocketRelic, on this phone or
  another one. Keep it for your own devices: it contains the game.
- **OBB data files:** some games (Gameloft's, for example) keep their data in a separate `.obb`
  file. Long-press the game and choose **Add OBB data file (Shizuku)** to copy it into
  `Android/obb/<package>/`, which Android 13+ otherwise blocks.
- **Cheat menu (opt-in):** tick **Cheat menu (single-player games)** when converting a game
  to add **Cheats** to its in-game menu (press Back in the game). Like Cheat Engine, it searches the game's own
  memory for a value (exact, or unknown and narrowed by increased/decreased), then edits or
  freezes it, and saves cheats per game. No root: it only reads the game's own process. Meant for
  offline single-player play; don't use it on purchases or paid content.
- **Windows Phone edition (in progress):** a second APK from the same build, with the
  [WPR](https://github.com/Bubbleshum/WPR) runtime built in, for Windows Phone 7/8 games (XNA
  works best). Games are added under MANAGE and play from the same library, with their own log
  export. See [Windows Phone edition](winphone/README.md).
- **GameMaker engine (beta):** a built-in translated engine for some GameMaker games.

## Reporting a problem

Reports go to PocketRelic's GitHub page as an issue, so you need a free GitHub account. Nothing
is sent from the app by itself: you fill in the form and submit it.

**Get the log first.** It's what makes a report useful.

*OUYA games:*
1. Play the game until the problem happens, then close it.
2. Long-press the game in **PLAY**, choose **Save game log** and pick where to save it. The log
   holds the game's last three runs and how Android says each one ended.

*Windows Phone games (Windows Phone edition):*
1. Long-press the game and choose **Play with logging**, then play until the problem happens.
2. Long-press the game again and choose **Export Windows Phone logs**. This saves one `.zip`.

**Then report it:**
1. Long-press the game and choose **Report a problem → Open the form**. GitHub's form opens in
   your browser with the game, your phone and your PocketRelic version filled in.
2. Fill in the rest of the form (below), attach the log, tick the box and submit.

You can also open an issue directly on the [Issues](https://github.com/Hcode91/PocketRelic/issues)
page and fill in the same form.

**The report form:**

| Field | What to write | Example |
| --- | --- | --- |
| Game (required) | The game's name, and its package name if you know it (filled in from the app) | Maldita Castilla (com.locomalito.maldita) |
| Which PocketRelic (required) | OUYA (`PocketRelic-x.y.z.apk`) or the Windows Phone edition (`PocketRelic-WindowsPhone-x.y.z.apk`) | OUYA |
| PocketRelic version (required) | Filled in from the app; also in Android's app info or the APK's file name | 0.2.1 |
| Phone and Android version (required) | Filled in from the app | Samsung Galaxy S23, Android 15 |
| What happened (required) | What you did, what you expected, and what happened instead (crash, black screen, no sound, controls not working...) | Chose New Game; the screen went black and the game closed. |
| Log | The saved log file or `.zip`, attached by dragging it in or tapping to attach | |
| Files (required) | Tick the box to confirm you haven't attached or linked any game files | |

Reports take logs and screenshots only. A check runs on every report and comment: uploaded files
other than text logs, PocketRelic's own log `.zip` and pictures or videos, and links to game or
archive files, are taken out automatically, with a comment saying why. Screenshots of the problem
are welcome.

## Releases

Untested changes go on the `dev` branch. Every push to any branch builds a test APK, which you
download from that run's page under *Actions*; nothing from `dev` is published. Once a change
works, merge `dev` into `main` with a pull request. Each push to `main` updates the public
*latest* pre-release.

To publish a version, add a section for the new version to [CHANGELOG.md](CHANGELOG.md) (a heading like `## 0.2.0`),
then either push a tag such as `v0.2.0`, or open Actions → *Android APK* → *Run workflow* and
enter the version (`0.2.0`), which also works from the GitHub app on a phone. CI builds both APKs with that version, signs them with the
release key (it refuses to publish without it) and creates the release, with that changelog
section as its notes.

## Building

GitHub Actions builds the APK on every push (`.github/workflows/android.yml`). Locally, run
`gradle assembleDebug`. The host test suite is `gradle :app:testHost`. Signing is explained in
[docs/signing.md](docs/signing.md), and the development history in
[docs/development-log.md](docs/development-log.md).

New to the code? [DEVELOPING.md](DEVELOPING.md) is a map of the project: the folders, how a
conversion works, and how to fix a game.

## Credits

- **[WPR (Windows Phone Runner)](https://github.com/Bubbleshum/WPR)** by MediaExplorer (MIT),
  with its own components (FNA, SDL, FAudio, FFmpeg and others): the Windows Phone runtime in the
  Windows Phone edition, via PocketRelic's fork [WPR-droid](https://github.com/Hcode91/WPR-droid).
- **[stouyapi](https://github.com/cweiske/stouyapi)** and the
  [ouya.cweiske.de](http://ouya.cweiske.de) community server by Christian Weiske, for the Store.
- **[Shizuku](https://shizuku.rikka.app/)** API (Apache-2.0) by RikkaApps.
- **[dexlib2/smali](https://github.com/JesusFreke/smali)** (BSD-3-Clause), **apksig**
  (Apache-2.0) and **Guava** (Apache-2.0), used to convert and re-sign games.
- **[dynarmic](https://github.com/azahar-emu/dynarmic)** (0BSD) and **Boost** (BSL-1.0) in the
  GameMaker engine.

The full notices are in the app under **MANAGE → Licences**.

## AI use

PocketRelic was built with heavy use of AI. Most of its code and documentation was written by
Anthropic's Claude, working from my direction, testing and review on a real phone with real games.
It hasn't had the years of use that long-established software has, so please report anything
that doesn't work.

## Licence

PocketRelic is free software: you can redistribute it and/or modify it under the terms of the
GNU General Public License as published by the Free Software Foundation, either version 3 of the
License, or (at your option) any later version. It is distributed WITHOUT ANY WARRANTY; see
[LICENSE](LICENSE) for the full text.

Copyright (C) 2026 Hcode91

Third-party components keep their own licences: Shizuku API (Apache-2.0), dexlib2/smali
(BSD-3-Clause), apksig (Apache-2.0), Guava (Apache-2.0), dynarmic (0BSD) and Boost (BSL-1.0).
OUYA is a trademark of its respective owner.
