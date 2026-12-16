# PPRERE — Minecraft Teammate

PPRERE is a server-side companion mod for Minecraft Java 26.2. The goal is to create a genuine co-op partner rather than a pet that only follows the player.

The companion's decisions run on the server through Minecraft's entity AI and SmartBrainLib. There is no external AI service, account, API key, or network dependency.

## Development roadmap

### Stage 1 — Companion brain foundation

- Persistent owner identity and saved orders.
- Follow, guard, and hold-position orders.
- Tactical target selection: hostile mobs attacking the owner receive priority over idle nearby hostiles.
- Guard mode only engages mobs that have selected the owner or teammate.
- Hold mode defends its local area and still responds to direct threats against the owner.
- Closes distance when far away, uses lateral movement in close combat, and attacks on a controlled cooldown.
- Drops unreachable targets so the brain can reassess instead of repeatedly pushing against a blocked path.
- Status reports the current order, health, and combat target.

### Stage 2 — Team combat

- The companion prioritises enemies that are currently attacking the owner.
- The companion recognises the hostile target the owner has most recently hit and helps finish that fight.
- `/teammate focus` explicitly tells every nearby owned companion to focus the owner's current hostile target.
- Multiple companions belonging to the same owner converge on the same player-selected target.
- Combat approach speed adapts to the current order; close-range strafing uses a tighter distance suited to a melee teammate.
- Melee attacks use a shorter, slightly varied cooldown to avoid a rigid attack rhythm.
- Player targets are only eligible when the owner has actively engaged them, while allied targets are excluded.

The combat system uses server-side target memory and SmartBrainLib behaviours. It does not claim to be a full human-level PvP bot; timing, terrain use, defensive reactions, and balance still need in-game testing during Stage 4.

### Stage 3 — Shared survival and progression

Planned: resource tasks, exploration support, shared base work, persistent adventure notes, and a progression system that improves the companion over time.

### Stage 4 — In-game verification and fixes

Test the complete gameplay loop in a real world or server, collect logs and reproduction steps, and fix stability, AI, balance, and compatibility issues.

## Commands

- /teammate spawn — create your companion.
- /teammate follow — follow and engage nearby hostile mobs.
- /teammate guard — stay with you and prioritise enemies targeting you.
- /teammate stay — hold the current area and defend it.
- /teammate focus — help finish the hostile target you most recently hit.
- /teammate status — show order, health, and current target.

## Build

Requirements: Java 25 and Gradle 9.8.2.

Run ./gradlew build

The build produces a mod jar in build/libs/.

## Dependencies

- Minecraft 26.2
- Fabric Loader 0.20.1
- Fabric API 0.161.1+26.2
- SmartBrainLib 2.0.3 for Fabric 26.2

SmartBrainLib provides reusable sensors and behaviours. Navigation, target selection, command state, and save data are handled on the Minecraft server.
