# PPRERE — Minecraft Teammate

A deterministic, server-side Minecraft companion NPC for Java Edition 26.2.

The project intentionally does **not** use machine learning, an LLM, external APIs, or cloud services. Behaviour is implemented with ordinary game logic and SmartBrainLib.

## First milestone

- Spawn a persistent companion with `/teammate spawn`.
- Bind it to the player who spawned it.
- `/teammate follow` and `/teammate stay` switch its movement mode.
- It follows using Minecraft navigation and SmartBrainLib's brain behaviours.
- It detects hostile monsters and defends itself with a sword.
- The owner UUID and follow mode are saved with the entity.

## Build

Requirements: Java 25 and Gradle 9.8.2.

```bash
./gradlew build
```

The build produces a mod jar in `build/libs/`.

## Dependencies

- Minecraft 26.2
- Fabric Loader 0.20.1
- Fabric API 0.161.1+26.2
- [SmartBrainLib 2.0.3](https://github.com/Tslat/SmartBrainLib) for Fabric 26.2

SmartBrainLib supplies the brain, sensors, and reusable behaviour primitives. Navigation itself uses the server-side Minecraft mob pathfinder; no client bot is involved.

## Commands

- `/teammate spawn`
- `/teammate follow`
- `/teammate stay`
- `/teammate status`

This is the first playable foundation, not the finished autonomous survival player. Resource gathering, crafting, construction plans, skill progression, and longer-term world memory are planned as separate systems after the companion loop is compiled and tested.
