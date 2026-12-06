# Working on PocketRelic

A short map of the code for anyone who wants to change it. The README covers using the app; the
`docs/` folder has a write-up for most individual repairs.

## The idea

OUYA games are ordinary Android apps built for Android 4.1. Today's Android refuses to install
apps that old, and many of them no longer start. PocketRelic **converts** a game's original APK:
it raises the target version, applies repairs for known problems, can add on-screen controls and
a cheat menu, re-signs it, and has Android install the copy. The converted game then runs as a
normal app.

There are two other ways to play, used less:

- The **engine** (`engine/`), which runs a game's 32-bit ARM native code on a 64-bit-only phone
  inside PocketRelic itself (used for the beta *GameMaker engine* option).
- **Windows Phone games** (Windows Phone edition only), run by WPR inside PocketRelic
  (`winphone/`, `WinPhone.java`).

## Folders

| folder | what is in it |
| --- | --- |
| `app/` | the PocketRelic app: library, conversion, store, log capture, Windows Phone launcher |
| `game-bridge/` | code that is **added to each converted game**: touch controls, controller routes, cheat menu, the game log provider |
| `engine/` | the C++ engine: an ARM CPU (dynarmic), an ELF loader, and stand-ins for Android's C, GL and JNI libraries |
| `lowaddr/`, `glcaps/`, `cheatmem/` | small native libraries added to converted games when needed |
| `winphone/` | scripts and the bridge that build WPR into the Windows Phone edition |
| `tests/` | host tests, run on a computer without a phone |
| `scripts/` | test and helper scripts (repair tests on real game libraries, licence notices) |
| `docs/` | write-ups of individual repairs, the store, controls, signing and the history |

## How a conversion works

1. **MainActivity** (*MANAGE → Add game*) copies the chosen APK and asks
   **ApkRepairAssessment.inspect** what it is and which route fits.
2. **ApkRebuilder.prepareForInstall** writes the converted APK:
   - **ManifestPatcher** raises the target Android version and fixes the manifest;
   - **SharedCompatibilityRepairs** runs the repair rules (the `*Rule.java` and `*Repair.java`
     files), each one fixing one known problem only when its exact pattern is found;
   - **GameCompatibilityPatcher** hooks the launch activities so `game-bridge`'s
     **TouchControls** appears in the game, if chosen;
   - the `game-bridge` code and any needed native libraries are added.
3. **GameSigner** signs the copy, and **GameInstaller** (or **ShizukuInstaller**) installs it.
4. The game appears under *PLAY*; tapping it launches the installed copy.

Every step writes to a report shown to the player, so a repair that did not apply says why.

## Patterns worth knowing

- **Rules change DEX with dexlib2.** A rule finds the exact instructions it repairs (a call, a
  field, a method shape) and leaves the game alone otherwise. Never match on a game's package
  name or title: rules are general and say so in their class comment.
- **Game-bridge input "sinks".** `VirtualPad` holds the pad's state and passes it to a sink: the
  engine's own input route when one is detected (OUYA native, legacy OUYA JSON, Marmalade,
  GameMaker, UE3, AIR), Android gamepad or key events otherwise, or a virtual controller device
  through Shizuku.
- **Logs.** Converted games carry a log provider (`GameLog`); `LaunchLogService` collects a
  game's output while it runs; `CrashCaptureActivity` captures the system log through Shizuku.
- **Paid content stays paid.** Nothing may unlock purchases; store-offline repairs only stop
  crashes.

## Fixing a game

1. Get the log (long-press the game → *Capture log + export APK*, or the game's own log).
2. Find the first real error, not the loudest one.
3. Write a rule that matches the general pattern behind it, with a host test in `tests/`, and a
   short note in `docs/` if it is not obvious.
4. Run the tests: `gradle :app:testHost` (and `scripts/test-compatibility.sh`).

## Rules

- Push untested work to `dev`, and merge it into `main` once it has been tried on a phone.

- No game files in the repo or in issues.
- Keep repairs general and explained.
- The README and CHANGELOG say what changed for players.
