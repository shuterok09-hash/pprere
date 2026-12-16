# PPRERE — Autonomous Minecraft Teammate

PPRERE is a server-side companion for Minecraft Java 26.2. The goal is a genuine co-op partner that makes its own decisions instead of waiting for player-issued orders.

The companion uses Minecraft's server-side entity AI and SmartBrainLib. There is no external AI service, account, API key, or cloud dependency.

## Development roadmap

### Stage 1 — Companion brain foundation

- Persistent owner identity.
- Autonomous following and self-defence.
- Threat selection prioritises mobs attacking the owner.
- Closes distance, strafes in melee range, and recovers from unreachable targets.

### Stage 2 — Team combat

- The companion recognises the hostile target the owner has most recently hit and helps finish that fight.
- It prioritises enemies that are currently attacking the owner.
- Multiple companions belonging to the same owner converge on the same player-selected target.
- Combat approach speed and melee rhythm are adjusted for closer team fighting.

### Stage 3 — Autonomous survival and progression

- Manual follow, guard, stay, focus, and status commands are removed. The companion follows and protects its owner automatically.
- Nearby dropped loot is collected while travelling with the owner and transferred into the owner's inventory.
- Items deliberately dropped by players are ignored; if the owner's inventory is full, the remaining stack stays in the world.
- The companion earns experience for fights in which it or its owner contributed to the kill.
- The companion also earns exploration experience when it discovers a new biome.
- Persistent levels increase maximum health, attack damage, and movement speed.
- Up to 64 discovered biome IDs are remembered and saved with the companion.

### Stage 4 — In-game verification and fixes

Test the complete gameplay loop in a real world or server, collect logs and reproduction steps, and fix stability, AI, balance, and compatibility issues.

Stage 3 is an autonomous survival foundation, not a claim that the companion already mines arbitrary blocks or builds a base. Those tasks need safe tool handling, world-interaction rules, and in-game balancing.

## Player interaction

There is only one recruitment command:

- \`/teammate spawn\` — meet your companion for the first time.

After recruitment, there are no movement or combat control commands. The companion chooses targets, follows, protects, collects nearby dropped loot, shares it, explores with the player, and develops independently.

## Build

Requirements: Java 25 and Gradle 9.8.2.

\`\`\`bash
./gradlew build
\`\`\`

The build produces a mod jar in \`build/libs/\`.

## Dependencies

- Minecraft 26.2
- Fabric Loader 0.20.1
- Fabric API 0.161.1+26.2
- SmartBrainLib 2.0.3 for Fabric 26.2

SmartBrainLib provides the brain, sensors, and reusable behaviour primitives. Navigation, target selection, loot sharing, progression, and companion memory run on the Minecraft server.
