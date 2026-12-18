# Reference gameplay observation: Sand Blocks: Drop Puzzle

- Package: `com.uncosoft.wordpuzzle` (label "Sand Blocks")
- Publisher: Rollic Games (game listing sources: Google Play / analytics listings)
- Version installed: 0.2.8 (versionCode 1992, APKPure XAPK). Newest 1.3.0 (versionCode 4702, minSdkVersion 32) refused to install on this device.
- Source: APKPure XAPK bundles sideloaded
- Device: `RefGames_X86`, Android 11 (API 30), 1080x2340, x86_64 with ARM translation (`libndk_translation`)
- Observed on: 2026-12-13/14
- Levels played: **none — zero gameplay frames observed**

## Outcome first

**This reference is a blocked-run report, not a gameplay run.** Every published build of
the game observed here fails at startup on a Google Play Pairip license check and is
routed to the Play Store sign-in wall. No gate or CAPTCHA was bypassed. Nothing below
counts as observed gameplay; gameplay content is listed separately as unverified
third-party descriptions.

## The gate (directly observed, exact sequence)

Observed on both 0.3.5 and 0.2.8; identical behavior. Timeline from device `logcat`
(0.2.8 run, launched 12-14 00:39:34):

1. `START u0 ... cmp=com.uncosoft.wordpuzzle/com.rollic.elephantsdk.ElephantActivity` — launcher activity starts, process forks, Unity 6000.0.72f1 engine initializes.
2. `I Unity   : ApplicationInfo 'com.uncosoft.wordpuzzle', Version '0.2.8', Min API Level '23', Target API Level '36'` and `Built from '6000.0/staging' branch, Version '6000.0.72f1 (...)', Build type 'Release', Scripting Backend 'il2cpp', CPU 'arm64-v8a', Stripping 'Disabled'` — engine runs correctly under ARM translation (Unity also logs `SystemInfo CPU = x86-64, Cores = 1, Memory = 1980mb`, i.e. the emulator reports an x86-64 host to the ARM-translated engine).
3. `START u0 {... pkg=com.uncosoft.wordpuzzle cmp=com.uncosoft.wordpuzzle/com.pairip.licensecheck.LicenseActivity ...}` — the Pairip (Google Play app integrity/anti-piracy) license activity runs. On the 0.3.5 run this fired within ~3 s of engine start; on 0.2.8 it fired ~43 s in, after Unity init.
4. License check fails (sideloaded app, no Play account on device):
   `START u0 {act=com.google.android.finsky.LAUNCH_PLAY_PASS_PAYWALL_PAGE dat=playPassPaywall:/com.uncosoft.wordpuzzle pkg=com.android.vending cmp=com.android.vending/com.google.android.finsky.activities.MainActivityPrivate ...}` — the Pairip redirect opens the Play Store "Play Pass paywall" page.
5. Play Store, with no Google account on the emulator, shows its entry sign-in screen:
   Google Play logo, "Sign in to find the latest Android apps, games, movies, music, & more", blue "Sign in" button.
6. The game process then finishes itself and dies:
   `ActivityManager: Process com.uncosoft.wordpuzzle (pid ...) has died: prcp CEM`, `WindowManager: WIN DEATH: Window{... com.uncosoft.wordpuzzle/com.rollic.elephantsdk.ElephantActivity}`, and shortly after `ActivityManager: Killing ...:com.uncosoft.wordpuzzle/u0a155 (adj -10000): start timeout`.
7. Pressing Android back exits the Play Store page to the launcher, not to the game — the game task is already gone.

Bypassing this requires either a Google Play account sign-in (a gate) or patching the
Pairip protection out of the APK (anti-piracy bypass). Neither was attempted, per the
task's explicit instruction.

The redirect is publisher-wide, not build-specific: `com.pairip.application.Application`
and `com.pairip.licensecheck.LicenseActivity` are present in the manifests of the newest
(1.3.0), the tested intermediate (0.3.5) and the oldest (0.2.8) published builds.

## Install results by build

| Build | versionCode | XAPK size | minSdk / targetSdk | Install on Android 11 (API 30) | Observed at launch |
|---|---|---|---|---|---|
| 1.3.0 (newest) | 4702 | 393,696,271 | 32 / 36 | **Fails**: `INSTALL_FAILED_OLDER_SDK ... (at Binary XML file line #3): Requires newer sdk version #32 (current version is #30)`. `install_pkg.sh` with `FORCE_SDK=1` (`--force-sdk`) fails with the identical error — the check happens during manifest parsing, before any override applies. | not runnable |
| 0.3.5 | 3200 | 307,912,553 | 24 / 36 | Succeeds (`install-multiple -r -g`, base + config.arm64_v8a) | purple splash ~3 s → Pairip license activity → Play Pass paywall → sign-in page → process death |
| 0.2.8 (oldest) | 1992 | 356,001,480 | 23 / 36 | Succeeds | Unity init (+Firebase Crashlytics, Firebase Analytics, ad/attribution SDK jobs) ~43 s → same license/paywall/redirect/death |

The APKPure version listing exposes 0.2.8 through 1.3.0 (0.2.8, 0.3.2, 0.3.5, 0.3.6,
0.3.7, 1.0.0, 1.0.1, 1.1.0, 1.1.1, 1.2.0, 1.2.1, 1.3.0). Only the three builds above were
downloaded; intermediate builds were not individually tested, but all three tested
builds contain identical Pairip components, so the gate is expected to cover the whole
range.

## What is verified about the app from its bundles (not gameplay)

- Engine: Unity 6000.0.72f1 Release, il2cpp scripting backend, arm64-v8a native split
  (`config.arm64_v8a.apk` ~64–64 MB + base ~330 MB Java/native assets). The engine ran
  on this emulator under translation, so the block is licensing, not hardware or API level.
- Permissions (0.3.5): `INTERNET`, `ACCESS_NETWORK_STATE`, `ACCESS_WIFI_STATE`,
  `com.google.android.gms.permission.AD_ID` (×2), `ACCESS_ADSERVICES_AD_ID`,
  `ACCESS_ADSERVICES_ATTRIBUTION`, `ACCESS_ADSERVICES_TOPICS`,
  `ACCESS_ADSERVICES_CUSTOM_AUDIENCE`, BILLING, `com.android.vending.CHECK_LICENSE`,
  `VIBRATE`, `WAKE_LOCK`, `POST_NOTIFICATIONS`, `FOREGROUND_SERVICE`, Play Install Referrer
  receiver bind, FCM receive, Amazon `privacypass.ATTEST` — a standard ad-supported,
  free-to-play puzzle profile.
- Activities: launcher `com.rollic.elephantsdk.ElephantActivity` (Rollic's shared splash/
  bootstrap activity) plus the Pairip pair. No gameplay activity is directly named in the
  manifest excerpt; no level strings or board geometry were extractable from the run.

## Playable loop — not observed

## Board and entities — not observed

## Input — not observed

## Move legality and rejection — not observed

## Resolution order — not observed

## Win, loss, terminal — not observed

## Progression — not observed

## Scoring and economy — not observed

## Timing — not observed

## Explicitly out of scope

Everything in-game. Nothing but the engine bootstrap and the license redirect was ever
displayed.

## Gameplay claims from third-party descriptions — UNVERIFIED

None of the following was observed in this session. It is recorded only as external
descriptions (store listing text and third-party guides, retrieved 2026-12-13), and it is
unverified:

- Store/aggregator copy describes a "colorful sand flows with real physics" puzzle grid
  where the player fills matching-colored pits before a countdown timer ends.
- Third-party guides describe a grid populated by colored sand blocks and Tetris-shaped
  empty pits, and three loop verbs: pull the sand, fill the pits, clear the board. One
  guide's phrasing ("swipe to drag") is consistent with the task brief's hypothesis of a
  top-down board where blocks are dragged into pits, but the actual geometry, input
  method, collision model, sand pouring rules, timer, and win/loss conditions were **not
  confirmed here in any way**.
- Analytics listing: free with in-app purchases, ad-supported, puzzle category,
  ~1.2M+ installs per that listing.

## Unknowns

Everything about gameplay: board geometry (top-down vs side-view gravity), what the
player actually taps or drags, block/pit shapes, collision and stacking, how sand
dissolves or pours, win/loss/timer rules, level progression. The emulator's ARM
translation is confirmed working for this app (engine and ad-SDK initialization reached);
the only blocker is the Play licensing gate.

To make this reference completable: run the game on a device with a Play Store account
signed in and the app obtained through Play Store (the Pairip check passes for
Play-installed copies), or record it from a physical device that can install from Play.
A newer emulator at API ≥ 32 would additionally be needed only if observing build 1.3.0.

## Evidence

- `/home/max/refgames/shots/sand-blocks/01_splash_elephant.png` — full-screen solid deep-indigo/purple field with no UI elements, ~3 s after launch (the Unity/Rollic boot splash during engine bootstrap). Proves the process rendered and the app itself started; no playable content was shown.
- `/home/max/refgames/shots/sand-blocks/02_play_store_gate_0.2.8.png` — Google Play sign-in page reached after the Pairip license check on 0.2.8; the game has not produced any gameplay screen at this point.
- `/home/max/refgames/shots/sand-blocks/03_play_store_gate.png` — same sign-in wall (0.3.5 run); the redirect target is the Play Pass paywall activity `com.google.android.finsky.activities.MainActivityPrivate` for `com.uncosoft.wordpuzzle`.
- `/home/max/refgames/shots/sand-blocks/04_play_store_gate_0.2.8_later.png` — the identical wall again later in the 0.2.8 run, with the game process already dead behind it (see logcat lines above).
- `logcat` evidence quoted verbatim above (12-14 00:39–00:40): Pairip `LicenseActivity` start, `LAUNCH_PLAY_PASS_PAYWALL_PAGE` intent, `Process com.uncosoft.wordpuzzle ... has died`.
- Install failure evidence: `adb install-multiple` output `Failure [INSTALL_FAILED_OLDER_SDK: Failed parse during installPackageLI: ... (at Binary XML file line #3): Requires newer sdk version #32 (current version is #30)]` for 1.3.0, reproduced with and without `--force-sdk`.