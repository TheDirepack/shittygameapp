# Cut the Rope gameplay observations

- Package `com.zeptolab.ctr.ads`, bundle version 4.4.1 (3000110), according to the local bundle inventory.
- Device `RefGames_X86`, Android 11, 1080 × 2340.
- Observed 2026-12-12. Three tutorial puzzles in Level 1 were attempted. The first two advanced, and the third was automatically repeated after an incomplete star result.

## Play

The player cuts ropes by swiping across them. A candy attached to an anchor falls when released, and remaining ropes constrain its motion. The first tutorial instructed the player to deliver the candy to the character. Three stars were arranged along its path. The first rope cut led to the next puzzle automatically.

The second puzzle started with two ropes attached to the candy and three stars along a curved path. Cutting the left rope led to a “Great!” result with three filled stars, then the third puzzle appeared automatically. The precise sequence of physical contacts was not recorded frame by frame.

The third puzzle had three ropes and three stars. A horizontal swipe crossing the two upper ropes produced an “Almost!” result with two filled stars and one empty star. The same puzzle then restarted with all three stars present. The candy counter in the upper corner decreased from 4 to 3. Whether the candy reached the character in that attempt was not observed clearly, so the exact failure predicate remains unverified.

## Input and progression

A continuous horizontal pan across a rope cut it. A shorter-duration swipe was followed by an unchanged screen, but input delivery and timing were not isolated, so no minimum gesture speed or distance can be inferred. In the third puzzle a single pan crossed both upper ropes before the result appeared. Whether it cut both simultaneously was not visually verified.

The Level 1 header showed three connected progress circles. They filled as the tutorial moved through the three boards. A candy counter changed from 6 to 5 to 4 across the first two boards and then to 3 after the third attempt. Its full resource and replenishment rules were not tested.

## Unknowns

Exact collision boundaries, motion parameters, cut timing, behavior when the candy misses the target, the minimum stars required, restart behavior, and later puzzle elements remain untested. No later levels were reached.

## Evidence

- `/home/max/refgames/shots/cut-the-rope/stage2.png` captures the second board with two ropes and three stars.
- `/home/max/refgames/shots/cut-the-rope/two-stars.png` was requested after the two-star result, but its contents were not independently re-opened and may show the subsequent restarted board.
