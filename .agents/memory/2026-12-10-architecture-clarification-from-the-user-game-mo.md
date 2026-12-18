---
id: "2026-12-10-architecture-clarification-from-the-user-game-mo"
type: "constraint"
status: "active"
confidence: "verified"
updated: "2026-12-11T02:48:30Z"
tags: ["mechanics", "modularity", "shared-rules"]
---

Architecture clarification from the user: game modes must compose canonical mechanic modules rather than each implementing their own copies. Grid occupancy, dropping, and merging are independent modules (mechanics-grid, mechanics-drop, mechanics-merge); game controllers provide only typed policies and composition such as drop -> merge -> refill. The same separation must be applied to transfer, dispatch, and transport during integration. Duplicate private canonical algorithms are not allowed.
