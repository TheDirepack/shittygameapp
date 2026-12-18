---
id: "2026-12-11-2026-12-11-constructioncalc-api-36-emulator-user"
type: "gotcha"
status: "active"
confidence: "inferred"
updated: "2026-12-11T23:21:50Z"
tags: []
---

2026-12-11: ConstructionCalc_API_36 emulator userdata was corrupt (EIO on runtime-permissions.xml, fs-verity FILE CORRUPTED) which blocked boot and made the device hub time out; deleting the AVD's qcow2 userdata/cache/snapshot overlays and rebooting fixed it. The image is AOSP android-36/default/x86_64 with PlayStore disabled and abilist=x86_64 only, so Android reference games from the Modular Minigames pack (ARM/Unity) cannot install: NO_MATCHING_ABIS or MISSING_SPLIT. The app itself installs and plays on it.
