# Minecraft Army Battles - Major Gameplay and Army Management Expansion

## Phase 1: Soldier Identity and Display

- Load `src/main/resources/data/armybattles/soldier_names.json` and assign unique, persisted names to newly spawned Swordsmen where possible.
- Add separate client-persisted preferences for soldier-name and health-bar visibility, defaulting both to enabled.
- Update renderer behavior so name and health-bar visibility can change immediately and independently.
- Change the synced server soldier limit default from 32 to 50 without changing existing server config files.
- Keep existing Army Builder, ownership, and commands; do not change versions until a release is requested.

## Phase 2: Default Equipment and Combat

- Equip new Swordsmen with unenchanted diamond armor and weapons, while preserving existing soldier equipment.
- Add configurable server-side health regeneration delay/rate and disable regeneration during combat.
- Implement server-authoritative self-defense, friendly-fire protection, retreat/stop behavior, pursuit limits, and previous-order restoration.

## Phase 3: Soldier Roster and Management

- Add a scrollable My Soldiers tab with identity, status, health, equipment, location, and UUID.
- Support owner-only renaming, individual equipment changes, inspection, and confirmed dismissal.
- Persist roster changes in soldier entity data and validate all requests server-side.

## Phase 4: Loadouts and Bulk Equipment

- Add player-specific server-side loadouts for each soldier type.
- Apply a loadout only to newly created soldiers and preserve existing equipment.
- Add bulk selection, filtering, slot-level unchanged/replaced/cleared operations, and confirmation.
- Validate ownership and prevent duplication or unloaded-chunk equipment writes.

## Phase 5: Army Team Management

- Preserve one army per player but add multiple internal teams.
- Implement Default plus custom team creation, renaming, deletion, membership, bulk assignment, and team orders.
- Keep whole-army commands separate and persist team membership and orders.

## Phase 6: Friendly Team Battles

- Add GUI battle setup for selected teams and Training or Real Battle mode.
- Preserve friendly fire rules, health/equipment semantics, and previous orders.
- Restrict battle control to the army owner and safely cancel on logout.

## Phase 7: Army Persistence

- Persist all soldier/army state required for logout, login, server restart, and crash recovery.
- Remove soldiers without killing or dropping equipment on disconnect.
- Restore only valid saved soldiers near the reconnecting owner, with automatic deployment enabled.
- Prevent duplicates, bypasses, invalid positions, and dismissed/dead restoration.

## Phase 8: Stabilization

- Run integration and multiplayer testing on dedicated servers.
- Update README and development, architecture, and roadmap documentation.
- Record known limitations and run `./gradlew build`.
- Stop for explicit instruction before each phase after Phase 1.

## General constraints

- Server-authoritative gameplay, UUID/ownership validation, no client-trusted entity data.
- Reuse existing goals, payloads, persistence, scoreboard teams, and renderer systems.
- Avoid broad tick scans, force-loading, and high-frequency network traffic.
- Do not push commits, publish releases, bump version, or change the license during implementation.
