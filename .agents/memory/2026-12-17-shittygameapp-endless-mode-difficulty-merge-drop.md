---
id: "2026-12-17-shittygameapp-endless-mode-difficulty-merge-drop"
type: "decision"
status: "active"
confidence: "inferred"
updated: "2026-12-17T23:35:35Z"
tags: []
supersedes: []
sources: ["commit cc8e0b8 follow-up (uncommitted at time of writing)"]
---

shittygameapp: endless-mode difficulty (merge_drop, shape_board) is ranked by simulated SLACK via WitnessDifficultyEvaluator.slackMetric — a level where the mode's greedy solver (MergeDropSolver / ShapeBoardPlacer) dies immediately is hard, one it plays deep is easy; finite modes use survivalMetric or the WitnessSimulator witness replay.
