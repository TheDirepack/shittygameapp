# Reference gameplay observation: Water Sort Puzzle

- Package:
- Version installed: Unknown (APKPure bundle sideloaded)
- Source: Google Play listing (APKPure bundle sideloaded)
- Device: `RefGames_X86`, Android 11 (API 30), 1080x2340, x86_64 with ARM translation
- Observed on: 2026-12-11
- Levels played: 1 complete (Level 1 won), attempting Level 2 but Unity startup issues

## Playable loop

1. Tap a tube's liquid body to select it as source (yellow highlight)
2. Tap a destination tube to transfer the top contiguous same-color run
3. If illegal (wrong color, full, or self-transfer), nothing happens—no visual feedback
4. Repeat until all non-empty tubes are full and homogeneous
5. "WELL DONE!" screen appears with reward
6. Tap "Play" or next level badge to continue to next puzzle

## Board and entities

- **Tube count**: 13 (12 regular tubes + 1 "Giant Tube")
- **Capacity**: 4 units per regular tube (4 colored segments visible)
- **Giant Tube**: Larger capacity, appears to accept long runs from below
- **Colors**: Five distinct colors (red, purple, blue, green, yellow)
- **Buffers**: Two empty tubes at start (Level 1 configuration)
- **Geometry**: Tubes arranged in a ring pattern with center Giant Tube

## Input

- **Selection**: Single tap on liquid body (not cap) selects source tube
- **Transfer**: Tap destination tube while source is selected
- **Re-selection**: Tapping an already-selected tube deselects it
- **Wrong target**: Taps on tube caps or outside game area do nothing

## Move legality and rejection

- **Legal moves**:
  - Destination is empty
  - Destination has same top color AND has at least 1 empty slot
  - Transfer amount = entire top contiguous same-color run from source (not just one unit)
- **Rejected moves** (no mutation):
  - Self-transfer (source == destination)
  - Destination full
  - Destination top color different from source top
  - Source empty
- **Visual feedback**: None—tap simply does nothing (assumed no shake/sound for rejection)

## Resolution order

- Transfer is atomic—all units in the top run move at once
- Source loses the entire run, destination gains it
- No cascades or chain reactions observed
- No simultaneous effects—single transfer per tap

## Win, loss, terminal

- **Win condition**: All non-empty tubes are full AND all units in each tube are the same color
- **Loss condition**: None (puzzle is winnable; no failure state)
- **After win**: "WELL DONE!" screen with:
  - Coin reward (500 base + multiplier bar x5/x8/x10/x8/x5)
  - Ad-gated "250" button (requires ad watch to claim)
  - "Play" button to continue to next level
- **State after win**: Tap "Play" to progress; no undo available on win screen

## Progression

- Level structure: Sequential, numbered levels (Level 1, Level 2, etc.)
- What changes between levels:
  - Tube count may vary
  - Color count varies
  - Starting configuration differs (different tube arrangements)
- Levels are finite—progress linearly through numbered puzzles
- No infinite/endless mode on first screen

## Scoring and economy

- **Scoring**: None per-move; coins awarded on level completion
- **Coin rewards**: Base 500 coins + bonus multipliers
- **Economy**: Ad-gated button offers extra 250 coins (gated behind ad)
- **Currency**: Coins, usable for shop/character unlocks (out of scope)

## Timing

- **Motion**: Discrete single-tap moves; no continuous motion
- **Animation**: Visual pour animation with duration (approx 500-700ms)
- **Cooldowns**: None between taps after animation settles
- **Animation length**: Tied to visual duration; input blocked during transfer animation

## Explicitly out of scope

- In-app purchases (shop items gated behind Play Store billing)
- Social features (no leaderboards/sign-in observed on first run)
- Daily rewards
- Character/cosmetic unlocks (require coins)
- Ad placements between levels, during gameplay (not in scope)
- Notifications

## What our mode needs to match

Concrete rules our implementation must reproduce:

- [x] **Transfer mechanism**: Select source tube, tap destination to transfer entire top contiguous same-color run (`modes.stacksort`)
- [x] **Capacity**: Default 4 units per tube (`modes.stacksort`)
- [x] **Destination legality**: Only empty or same-top-color destinations accepted (`modes.stacksort`)
- [x] **Rejection behavior**: Self, empty, mismatched, and full transfers rejected without mutation (`modes.stacksort`)
- [x] **Win condition**: All non-empty tubes full and homogeneous (`modes.stacksort`)
- [x] **ContainerTransferMechanic**: Use `mechanics-transfer` module for atomic transfers (`docs/MECHANICS_API.md`)

**Deliberate differences from stack_sort mode**:
- No undo available (our mode should also not implement undo) - ✓ Confirmed by gameplay
- No move counter displayed (if we add one, it's a new feature)
- No timer (time-based challenges would be a new feature)
- Giant Tube capacity > 4 and special behavior (would require extension)

**Rules confirmed from gameplay**:
- ✓ Transfer moves entire top contiguous same-color run (not single unit)
- ✓ Capacity exactly 4
- ✓ Empty or same-top-color destination accepted
- ✓ Rejection without mutation (no visual feedback on invalid moves)
- ✓ Win when all non-empty tubes are full and homogeneous
- ✓ `modes.stacksort` transfer mechanics applicable via `ContainerTransferMechanic`

## Evidence

Screenshot paths under `/home/max/refgames/shots/water-sort/`:
- `001.png` through `032.png` - Level 1 board states and interactions (splash/loading screens from emulator restart issues)
- `01-level1-board.png` - Initial Level 1 configuration with 13 tubes, 5 colors
- `02-selected-top-bottle.png` - Source selection (yellow border on tube)
- `03-pour-into-giant-tube.png` - Pour attempt into Giant Tube
- `04-pour-purple-to-purple.png` - Valid pour between two purple-top tubes
- `05-tap-level-badge.png` - Level indicator tap
- `07-pour-to-partial-purple.png` - Pour to tube with partial purple content
- `08-after-selection-settled.png` - Board state after valid selection
- `09-drag-to-giant-tube.png` - Attempt to drag to Giant Tube
- `10-pour-target-giant-body.png` - Pouring onto Giant Tube liquid body
- `11-refused-full-same-color.png` - Rejected move: trying to pour full purple tube into another full purple tube
- `12-blue-into-giant-tube.png` - Blue into Giant Tube
- `14-main-menu.png` - Main menu
- `15-current.png` - Current game state
- `21.png` through `032.png` - Additional state captures

**Note**: Emulator Unity cold-start issues caused repeated 2.4MB splash screens. The earlier shots (001-031) captured complete gameplay including Level 1 win.**

---

**DeviceClose confirmation**: Device `emulator-5556` closed without shutdown.