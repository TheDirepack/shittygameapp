# Hole.io gameplay observations

- Package `io.voodoo.holeio`, version 2.60.1 (24291), according to the local bundle inventory.
- Device `RefGames_X86`, Android 11. Observed 2026-12-12.
- One initial level was played partially. No level completion or loss was observed.

## Controls and play

The tutorial says to drag to move, eat, and grow. Dragging produces a virtual joystick and continuously steers the blue-rimmed hole around a three-dimensional city. The camera follows the hole. Pedestrians move independently through the city. When the hole passed beneath two pedestrians, both disappeared and the displayed score increased from 2 to 4. It increased from 4 to 5 after approaching a small bag near rubbish containers. The exact moment of contact with that bag was not isolated.

The initial size is displayed as Size 1, accompanied by a partially filled orange bar. The bar filled further as the score increased from 1 to 5. The tutorial describes growing, but no size increase was observed during this session. Other colored holes and directional markers were visible. Their behavior and whether collisions between holes matter were not tested.

## Goal and timing

The level displays a score target of 500 and explicitly says that reaching 500 points wins the level. A countdown showed 14:56 shortly after the first drag and continued decreasing while the game was active. What happens when it reaches zero was not observed. The relation between item size, points awarded, and size progression remains unmeasured.

## Unknowns

Object eligibility, size thresholds, precise growth rules, rival interactions, boundaries, win and loss transitions, subsequent levels, and whether the countdown pauses need further play. The observations do not establish a full ruleset.

## Evidence

- `/home/max/refgames/shots/hole-io/goal.png` captures the 500-point instruction, score 5, Size 1 bar, and a countdown.
