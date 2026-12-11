# Registry, session, and progress contract

The `session` module integrates completed game modes without forcing their state or action types into a universal schema. It uses the generic contracts in `game-core`.

Required implementations after the mode agents land:

- `DefaultGameRegistry`: explicit bindings only, no dynamic discovery or menu stubs. Every registered game must have a working mode and generator. Duplicate IDs and missing dependencies fail at registration.
- `DefaultModeSession`: owns one controller and creates a `ModeSnapshot` containing all metadata needed to regenerate and restore it.
- `DefaultSessionFactory`: derives deterministic seeds when none are supplied, rejects generator/rules/version mismatches, and restores through `GameMode.create(level, restoredState)`.
- `AntArtMode` and `AntArtLevelGeneratorAdapter`: adapt the existing ant-art controller and `LevelSpec` generator to the generic mode contracts without changing their semantics.
- `WitnessReplayer`: replays `GameWitnessStep.Action` and `Work` through the real controller, rejects illegal actions, and returns a `WitnessReport`; finite puzzle witnesses must end `WON`.
- `InMemoryProgressStore`: starts progress per game and applies completion IDs idempotently. It is the test/default adapter, not a second persistent storage path.
- `StandardGameRegistry`: one canonical assembly of all completed modes, including the ant-art adapter. No catalog/research entries may be registered as placeholders.

Tests must prove registry lookup, deterministic session seeds, version mismatch rejection, exact snapshot/restore, ant-art adaptation, witness success/failure reporting, and idempotent completion. Add cross-mode witness tests for every registered finite game once its package lands. Keep serialization game-specific through `ModeStateCodec`; do not serialize arbitrary controller graphs.
