# Reference gameplay observation: <game name>

- Package:
- Version installed:
- Source: Google Play listing (APKPure bundle sideloaded)
- Device: `RefGames_X86`, Android 11 (API 30), 1080x2340, x86_64 with ARM translation
- Observed on: 2026-12-11
- Levels played: <count and how far>

## Playable loop

What the player does repeatedly, in order, and how the board changes each time.

## Board and entities

Geometry the rules depend on: grid size, cells, containers, slots, ports, tile sizes,
colour count, occupancy, spawn points, obstacles, capacities. Only what changes play.

## Input

Every recognised gesture/tap, what it targets, and what the game does with it
(including forbidden gestures and what happens when they are attempted).

## Move legality and rejection

What is a legal move, what is refused, and the exact visible consequence of a refusal
(no-op, shake, sound, resource spent, nothing at all). Include precedence when two rules
conflict (e.g. full destination vs wrong colour).

## Resolution order

The order operations resolve inside one action or one tick, including simultaneous
effects, chains, cascades and any "each element may resolve once" limits.

## Win, loss, terminal

Exact win condition, exact loss condition, and whether play continues afterwards.

## Progression

Level structure, what changes between levels (size, count, colours, timers, move limits),
and how the level index maps to difficulty. Note whether levels are finite or endless.

## Scoring and economy

Only the scoring that feeds gameplay (points per merge, stars, move budget). Skip ads,
shops, currency and battle-pass content unless they change the rules.

## Timing

Fixed-step or continuous motion, acceptable speeds, animation lengths that affect input
timing, and any cooldowns.

## Explicitly out of scope

List the non-gameplay surface seen but not recorded (ads, shop, social, notifications).

## What our mode needs to match

Concrete rules our implementation must reproduce, as a checklist. Cite the mode id and
the file that owns the rule. Mark anything the reference does that we deliberately do
differently.

## Evidence

Screenshot paths under `/home/max/refgames/shots/<game>/`, one line each describing what
the shot proves. Screenshots stay outside the repository.
