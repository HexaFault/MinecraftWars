# Development

## Baseline

- Minecraft: 26.4.1
- NeoForge: 26.4.1.3-beta
- NeoForge Gradle plugin: 7.1.39
- Java toolchain: 25
- Gradle wrapper: 9.2.1

This build targets Minecraft 26.4.1 with NeoForge 26.4.1.3-beta to support launchers that have not yet exposed later beta builds. NeoForge 26.4 is still a beta line, so loader APIs and build compatibility may change in later releases. The official 26.4 MDK targets Java 25, NeoGradle 7.1.x, and Gradle 9.2.1.

Run Gradle itself with Java 25 as well as compiling with the Java 25 toolchain. The first Minecraft decompile uses the active Gradle JVM.

## Player-looking soldiers

Do not extend `Player`. A custom NPC entity should extend a supported mob/entity base in the 26.4.1 API and use server AI plus a dedicated client renderer with a vanilla humanoid model. Verify the exact renderer and entity APIs against the mapped Minecraft/NeoForge sources before implementing the Swordsman.

Concerns to address in later phases:

- player models require a dedicated renderer and render state
- skin/name appearance is separate from entity ownership
- `Player` contains client-controlled movement and game-mode assumptions
- mob AI and navigation are a better fit for server-authoritative soldiers

## Working rules

- Keep gameplay decisions in server/common code.
- Never trust client ownership or target UUIDs.
- Add tests for validation and ownership before graphics.
- Compile after every gameplay phase.

## Commands

Build:

```bash
./gradlew build
```

Run client:

```bash
./gradlew runClient
```

Run dedicated server:

```bash
./gradlew runServer
```

## Army battle manual check

Install the mod on both the client and server, start a world, and press G. Set an army name and color, save, then spawn soldiers. Verify the color appears in the health bars and survives a restart. Issue Attack, Stop Attack, Hold, Follow, and Retreat; Stop Attack and Hold should leave soldiers in place, while Follow and Retreat resume following. On a dedicated server, confirm two players can rename/recolor only their own armies and cannot command each other's soldiers. The synced server config `armybattles-server.toml` controls the per-player loaded-soldier cap.
