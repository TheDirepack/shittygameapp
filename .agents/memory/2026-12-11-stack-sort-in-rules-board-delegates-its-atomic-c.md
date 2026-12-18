---
id: "2026-12-11-stack-sort-in-rules-board-delegates-its-atomic-c"
type: "decision"
status: "active"
confidence: "inferred"
updated: "2026-12-11T13:15:28Z"
tags: ["stacksort", "rules-board", "mechanics-transfer"]
---

stack_sort in rules-board delegates its atomic capped transfers to the shared ContainerTransferMechanic (mechanics-transfer) through StackSortRules, which adapts each stack as a Container (source top-to-bottom, destination bottom-to-top, policy = same-color-or-empty top, allowPartial) and translates mechanic rejection codes; undo replays through the same mechanic with a restore policy.
