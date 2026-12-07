# Changelog

Each release's section becomes its notes on the releases page. Add the next version's section
here before tagging it (see *Releases* in the README).

## 0.2.6

**Forsaken Planet**
- Gets past its login screen. LOOT's account server (lootnetworking.com) shut down, so the game
  stopped at "Try again". PocketRelic now answers it on the phone: guest login, LOOT login (any
  email and password work, they're only stored on your phone), the store, your loadout and match
  results.
- Your coins, XP, story progress and gear are saved on the phone (and included in save
  backups). As a guest the game itself only keeps your XP until you close it; make an account when
  it asks, or log in, to keep it.
- LOOT's item list and prices were on their server and are lost, so the store is rebuilt from the
  characters, UFOs, guns, hats and weapons in the game, with PocketRelic's own coin prices and
  level requirements. You start with 250 coins and a full starter loadout, and matches pay coins
  (10 + your score / 10). Nothing can be bought with real money.
- Convert the game again to get this.

**Games**
- OUYA Unity games that read their controls through the OUYA plugin now see controller input.
  The game's Unity code was asking Android for a library called `liblib-ouya-ndk.so`, which
  doesn't exist, so every button press went nowhere. PocketRelic now points it at the
  `lib-ouya-ndk.so` the game already ships and loads. Convert the game again to get this.
- Unity games that use the InControl input library (Stolen Presents) now see the "OUYA Game
  Controller". InControl only used its OUYA controller layout on Linux, so on a phone the
  controller was an unknown device and no button reached the game. For these games pick the
  input mode **Virtual controller (Shizuku)** for the touch pad. Convert the game again to get this.
- OUYA Unity games no longer throw away controller input from a controller the OUYA system
  doesn't know. The OUYA plugin only passed on buttons and sticks from controllers paired with
  an OUYA console; anything else (the virtual controller, a real pad on your phone) was logged
  as "Failed to find playerId" and dropped before Unity saw it. Those events now go to Unity.
  This is what was still stopping Stolen Presents. Convert the game again to get this.
- For OUYA Unity games that read controllers through Unity's own input (InControl, e.g. Stolen
  Presents), the touch controls' **Auto** mode now uses the **Virtual controller (Shizuku)**:
  these games only see real input devices, so the OUYA native route Auto used before did nothing.
  Until Shizuku connects, the pad still goes the old way. Convert the game again to get this.
- Stolen Presents' controls were still dead after those fixes, for three more reasons, all fixed:
  - The OUYA SDK gives each controller a player number by asking the OUYA console's controller
    service, which a phone doesn't have, so every controller was "player -1". The fix that hands
    out player numbers on the phone now also finds the SDK's lookups when the game's copy of the
    SDK has scrambled names, as Stolen Presents' does.
  - InControl only turned on its OUYA controllers on OUYA hardware. It now turns them on once the
    OUYA plugin has started.
  - The virtual controller now sends the OUYA button codes these games read (O, U, Y, A and the
    d-pad as OUYA keys).
  Use the **Virtual controller (Shizuku)** (Auto picks it when Shizuku is running). Convert the
  game again, from the original APK, to get this.

## 0.2.5

**Fixes**
- Adding a game no longer fails with "error constructing MAC" on some phones (Android 10 and
  some others). PocketRelic's built-in signing key was stored in a newer format those phones
  can't read; it's now stored in one every Android version reads. The key itself hasn't
  changed, so games converted before keep their saves and can be updated as normal.

## 0.2.4

**Jetpack Joyride 1.8.8**
- Plays fully offline. Converting the 1.8.8 APK (version code 1808007) now also:
  - turns off the "download the newest version" prompts, which appeared after a while of
    playing;
  - lets **S.A.M.** work without an internet connection. S.A.M.'s daily challenge used to wait
    for Halfbrick's server clock, which no longer exists; it now uses your phone's clock.
- Only that exact build of the game is changed, and nothing from the game is included in
  PocketRelic. Convert the game again to get this.

**Games**
- Old Android games that download their data (.obb) on first start, such as Jetpack Joyride
  1.8, can save it again: PocketRelic now makes the game's `Android/obb` folder before the game
  starts. Convert the game again to get this.

## 0.2.3

**In-game menu**
- Press your phone's **Back** button in a converted OUYA game for PocketRelic's menu, which
  slides out from the left. It has:
  - **Hide touch controls** / **Show touch controls**. Hidden means nothing of PocketRelic's is
    left over the game, not even a button. Each game remembers the choice.
  - **Input mode** (moved here from the old **Input** button).
  - **Cheats**, for games converted with the cheat menu (moved here from the **Cheats** button).
  - **Back (to the game)**, for games that use Back themselves, for example to pause.
  - **Quit game**, which asks first.
  - **Close menu**. Back closes it too.
- The **Hide pad**, **Input** and **Cheats** buttons are no longer drawn over the game.
- A controller's own B or Back button still goes straight to the game.
- **Start with the touch controls hidden** when converting a game, for playing with a controller.
- Games added before this version need adding again from their original `.apk` to get the menu.
  Adding a game again keeps its saves.

## 0.2.2

**Save backups**
- **Back up saves** and **Restore saves** in a game's long-press menu, for OUYA and Windows Phone
  games. A backup is a `.zip` you can keep, or restore on another phone: add the same game there,
  long-press it, choose **Restore saves** and pick the `.zip`. Restoring replaces the game's
  current saves; if the backup is for a different game or isn't a backup at all, nothing is
  changed.
- OUYA games added before this version need adding again from their original `.apk` first. Adding
  a game again keeps its saves.
- Windows Phone achievements aren't part of a backup.

**Other changes**
- **Export APK** in a converted OUYA game's long-press menu saves the converted `.apk` as a file,
  with no Shizuku. It installs by itself, without PocketRelic, so it can be kept as a backup or
  put on another phone.
- Test builds from main are named after the last release (for example `0.2.2-dev.12`).

## 0.2.1

**Reporting problems**
- Every OUYA game PocketRelic converts now keeps its own log, with no Shizuku needed. Long-press the
  game and choose **Save game log**: it holds the game's last three runs, how Android says the game
  ended (with the crash trace for a native crash or a freeze) and what is still in Android's log
  buffer. Only PocketRelic can read it. Games added before this version need removing and adding
  again from their original `.apk` to get it.
- **Report a problem** in a game's long-press menu opens the issue form on GitHub with the game,
  phone and PocketRelic version filled in.

## 0.2.0

The first public release of PocketRelic (previously called PocketMicro, and before that PocketOuya).

**OUYA games**
- Converts a game's original `.apk` so a modern phone installs and runs it: raises its target
  Android version, applies known compatibility repairs and re-signs it.
- Shared repairs for engines that crash on modern Android (Unity, Marmalade, Adobe AIR,
  GameMaker and others), matched by library fingerprints rather than game names.
- On-screen controls laid out like the OUYA controller, and an optional virtual controller
  (Shizuku) for games that only accept a physical one.
- Store: browse and download games from an OUYA community server.
- APK compatibility doctor, a global game log with full export, and crash capture.
- Optional cheat menu for single-player games.
- Beta GameMaker engine for some GameMaker games on 64-bit-only phones.

**Windows Phone games (Windows Phone edition)**
- Plays Windows Phone 7 and 8 games from `.xap` packages, using the WPR runtime: XNA games work
  best, Silverlight games run partly.
- Achievements and gamerscore, play with logging, and log export for bug reports.
- WP7 games with their own native code: an audio freeze on start and saves never being kept are
  fixed (found with Amazing Alex).

No games are included. PocketRelic never unlocks paid content.
