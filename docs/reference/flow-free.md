# Reference gameplay observation: Flow Free

- Package: `com.bigduckgames.flow`
- Version installed: 6.0 (versionCode 60001), as identified in the task; not independently verified
- Source: locally supplied split APK bundle
- Device: `RefGames_X86`, Android 11 (API 30), 1080x2340, x86_64 with ARM translation
- Observed on: 2026-12-12
- Levels played: 0; the device screenshot service failed before a board could be observed.

## Playable loop

Unverified. The main menu has a **free play** entry. Selecting it opens a level-pack list; **Classic Pack** was selected, but its resulting screen could not be inspected.

## Board and entities

Unverified. Pack names include 6x6 through 10x10 Mania, but their actual boards were not inspected.

## Input

A tap on **free play** opened the pack list. Gameplay input is unverified.

## Move legality and rejection

Unverified; no board or conflicting move was observed.

## Resolution order

Unverified.

## Win, loss, terminal

Unverified.

## Progression

The pack list displayed Classic Pack and Bonus Pack at 0/150, 6x6 through 10x10 Mania packs at 0/150, Rainbow Pack at 0/120, and Interval Pack at 0/150. What these counts represent and how levels progress were not tested.

## Scoring and economy

Unverified.

## Timing

The main menu includes a **time trial** entry; its rules and free-play timing are unverified.

## Explicitly out of scope

Ads, store, social and other non-gameplay surfaces were not investigated.

## What our mode needs to match

Reference gameplay was not observed, so no fidelity conclusion is justified. The existing `modes.connectpairs` / `connect_pairs` contract in `docs/GAME_MODES.md` specifies orthogonal disjoint paths, erase/retrace, and connection plus required-cell coverage; `mechanics-grid` in `docs/MECHANICS_API.md` owns occupancy validation and atomic rejections. Differences from the reference remain unverified.

## Evidence

No numbered screenshots were saved. The main menu and pack list were viewed through the device screenshot tool, but its subsequent calls failed; the visual observations above have no retained screenshot evidence. Re-run the gameplay study to establish all board rules and capture evidence.
