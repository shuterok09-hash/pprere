# PPRERE — Autonomous Minecraft Teammate

PPRERE is a server-side survival companion for Minecraft Java 26.2. It is designed to behave like a co-op teammate: it follows the owner, protects them, gathers nearby resources, crafts basic equipment, and works toward its own survival milestones.

The companion runs locally on the Minecraft server using vanilla world state, navigation, entity AI, and SmartBrainLib. There is no external AI service, account, API key, or cloud dependency.

## Current autonomous behaviour

### Team play

- Follows its owner without movement or combat commands.
- Chooses hostile targets independently and prioritises enemies attacking the owner.
- Closes distance, strafes in melee range, and recovers from unreachable targets.
- Stops survival work to help in combat, then resumes its current progression plan.
- Collects nearby drops and puts them into the shared player inventory. Items deliberately thrown by players are ignored.

### Survival and progression

- Keeps a persistent home anchor from the first recruitment. If the owner changes dimension or sleeps elsewhere, the companion updates its local home.
- Gathers nearby oak logs and stone, then progresses to coal and iron ore when it has the tools to mine them.
- Automatically turns oak logs into planks and planks into sticks.
- Crafts a wooden pickaxe, then a stone pickaxe, then an iron pickaxe when the required materials are available.
- Crafts and places a crafting table and furnace beside its home anchor. It uses the placed furnace and coal to smelt raw iron using the normal furnace block entity.
- Stores its short-term task and long-term milestone in entity data, alongside its owner, home, level, experience, kills, and explored biome IDs.
- The planner advances through wood tools, stone tools, a camp/furnace, the iron age, and exploration. It does not require the player to choose or queue these goals.

Resource gathering is intentionally conservative: it scans a small area around the companion, avoids mining blocks immediately beside the owner, and only targets oak logs, stone, coal ore, and iron ore. It does not tunnel through mountains to reach buried blocks.

## Known limitations

This is a working autonomous-survival foundation, not yet a full human-level Minecraft player. It does not currently build a house or walls, manage chests, farm food, cook meals, repair tools, handle every wood type, explore caves over long distances, or progress through the Nether and End. Navigation to deeply buried ore is limited by the current local resource scan. These are future gameplay systems, not features claimed to be complete.

## Player interaction

There is only one recruitment command:

- `/teammate spawn` — meet your companion for the first time.

After recruitment, there are no follow, guard, stay, focus, or status commands. The companion chooses its own tasks.

## Build and tests

Requirements: Java 25 and Gradle 9.8.2.

```bash
./gradlew build
./gradlew runGametest
```

The first command compiles the mod and its test sources. The second launches the Minecraft server GameTest runner. CI runs both commands and uploads the mod JAR only when they pass.

## Dependencies

- Minecraft 26.2
- Fabric Loader 0.20.1
- Fabric API 0.161.1+26.2
- SmartBrainLib 2.0.3 for Fabric 26.2
