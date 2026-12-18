---
id: "2026-12-11-shape-board-mode-rules-board-modes-shapeboard-im"
type: "fact"
status: "active"
confidence: "verified"
updated: "2026-12-11T13:10:01Z"
tags: []
---

shape_board mode (rules-board modes.shapeboard) implemented: square grid + 3-offer deterministic bag (ShapeBag, pure mix64, no platform random), complete-footprint placement via 4 rotations, simultaneous row/column clear with intersection cells removed once (ShapeBoardRules.clearedCells), refill on emptied hand, endless target loses only when no offer fits. Variant rule: even levelIndex = endless score level, odd = finite one-line puzzle (row 0 pre-filled except one seeded gap, hand leads with SINGLE, target Lines(1)); witnesses are verified through the real controller inside the generator (finite must reach WON). canPlace delegates to mechanics-grid GridOccupancyEngine (integration seam); bag/scoring/outcome policies remain mode-local. 60 tests green (rules-board, shapeboard only) on 2026-12-11.
