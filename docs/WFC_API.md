# Wave-function-collapse contract

Implement in `wfc/src/main/java/com/thedirepack/shittygameapp/wfc/` without editing the provided API data types or another module.

Required concrete class: `BoundedWaveFunctionCollapse(maxSteps: Int = 10_000)` implementing `WaveFunctionCollapse`.

- Deterministic seeded tile selection using tile weights and stable tile-list order for ties.
- A missing adjacency entry for a source tile/direction means every neighbor is allowed. A present entry with an empty set means no neighbor is allowed.
- For every orthogonally adjacent pair, enforce the source entry in that direction and the neighbor's entry in the opposite direction when those entries exist.
- Null tile colors represent empty pixels. A successful result assigns exactly one tile to every cell and returns those colors as a row-major `PixelGrid`.
- Use propagation and, if needed, backtracking. Return `Contradiction` for impossible configurations or when the explicit work budget is exhausted; never loop indefinitely or silently return a partially collapsed grid.
- Keep wave state, propagation, direction offsets/opposites, and selection logic in separate files where appropriate.

Tests must cover a small valid pattern, weighted/deterministic selection, missing versus empty adjacency, impossible rules, work-budget exhaustion, full-grid assignment, and at least 100 seeds. Do not build an Android UI or ant-art level adapter in this module.
