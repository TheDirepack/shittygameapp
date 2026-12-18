---
id: "2026-12-17-shittygameapp-any-code-path-that-probes-merge-dr"
type: "fact"
status: "active"
confidence: "inferred"
updated: "2026-12-17T23:36:14Z"
tags: []
supersedes: []
sources: ["debug session 2026-12-17"]
---

shittygameapp: any code path that probes merge_drop legality with MergeDropSlidePolicy/MergeDropPairingPolicy must pass the live nextItemId as firstNewItemId — output ids are tileId(nextId), so passing 0 collides with real tile ids (t1..) and MergeCandidate's require crashes. LevelSimulator/GreedyPolicySimulator and BoundedActionSearch in game-core are the canonical simulation/verification contracts; VerifiedLevelGenerator (level-generation) only emits levels its simulator proves playable.
