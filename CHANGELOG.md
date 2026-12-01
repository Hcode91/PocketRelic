# Changelog

Each release's section becomes its notes on the releases page. Add the next version's section
here before tagging it (see *Releases* in the README).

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

**Launching from other apps**
- Home-screen tiles and launchers such as BacklogQuest can start a game directly
  (`com.hcode91.pocket.LAUNCH_GAME`).

No games are included. PocketRelic never unlocks paid content.
