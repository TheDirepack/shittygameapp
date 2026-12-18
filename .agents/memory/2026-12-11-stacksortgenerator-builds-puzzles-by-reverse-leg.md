---
id: "2026-12-11-stacksortgenerator-builds-puzzles-by-reverse-leg"
type: "fact"
status: "active"
confidence: "inferred"
updated: "2026-12-11T13:15:34Z"
tags: ["stacksort", "generator"]
---

StackSortGenerator builds puzzles by reverse legal-predecessor construction (StackSortScramble): from a solved board it randomly creates checked legal predecessors, never stepping into an already-won state; the witness is the forward action sequence validated by replay through the real controller before the level is returned, so every level is guaranteed winnable without naive shuffling.
