# Development

## Baseline

- Minecraft: 1.21.1
- NeoForge: 21.1.269
- NeoForge Gradle plugin: 7.0.170
- Java toolchain: 21
- Gradle wrapper: 8.14.3

Minecraft 1.21.1 and NeoForge 21.1.x provide a stable Java 21 baseline. Minecraft 26.1 is currently beta and requires Java 25, making it premature for this new project.

## Player-looking soldiers

Do not extend `Player`. A custom NPC entity should extend a supported `LivingEntity` or `PathfinderMob`, such as `HumanoidMob` if the target API exposes a suitable base. In Minecraft 1.21.1, the simplest maintainable approach is a custom `LivingEntity`-derived mob using a vanilla humanoid model and registered equipment, with server AI and a dedicated client renderer.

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
