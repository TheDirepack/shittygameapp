# Mob Control gameplay observations

- Package `com.vincentb.MobControl`, version 3.26.2 (19969), according to the local bundle inventory and loading screen.
- Device `RefGames_X86`, Android 11. Observed 2026-12-12.
- First tutorial field played through the destruction of its tower. The following field was viewed but not played.

## Controls and units

The tutorial instructs the player to hold to shoot. Holding a finger down made the cannon release a stream of blue units, which ran forward. Dragging horizontally moved the cannon along a horizontal rail and directed the stream into a different lane. Releasing stopped the input; units already launched continued moving.

The first field contained a narrow central divider and several successive gates marked ×2 on the right. A stream routed through the gates expanded into a visibly large crowd. The tutorial describes these as multipliers. Individual gate crossing counts were not measured, so the exact multiplication order and spawn placement remain unverified.

## Barrier and tower

A barrier across the field initially displayed `0/100` and `PUSH`. Arriving blue units gathered against it, and its counter rose. Once a large crowd had accumulated, its chains broke and the barrier moved toward the tower. The exact threshold and behavior if units leave or are removed were not isolated.

The tower initially displayed `15.0K` and emitted projectiles toward the advancing crowd. The tutorial instructed the player to reach and destroy the tower. After sustained firing the tower value fell to `3.7K`, then the tower disappeared and the camera advanced to another field. Individual hit damage and projectile effects were not measured.

## Next field and unknowns

The next field had ×3 and ×2 gates in the central lane, an additional ×10 gate on the right, a green tube and walls. Its tube behavior was not tested. No failure, enemy unit combat, cannon firing rate, cooldown, exact victory condition, or later progression was established. Destruction of the first tower advanced play, but no final victory screen was observed.

## Evidence

- `/home/max/refgames/shots/mob-control/barrier.png` captures the crowd pushing the barrier and the stacked multiplier gates.
- `/home/max/refgames/shots/mob-control/second-board.png` captures the next field and its gate arrangement.
