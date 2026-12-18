---
id: "2026-12-10-2026-12-11-emulator-reference-game-validation-is"
type: "gotcha"
status: "active"
confidence: "verified"
updated: "2026-12-11T03:12:55Z"
tags: ["emulator", "reference-games", "device-tools"]
---

2026-12-11 emulator reference-game validation is blocked: ConstructionCalc_API_36 booted as emulator-5554, but agent-device commands 'apps' and 'open com.android.vending --foreground' both failed with Daemon request timed out, and device_screenshot then failed that the device hub could not complete the request. No reference games were installed or observed, and no adb fallback was used. Retry through device_list/device_open only after the device hub/agent-device daemon is healthy.
