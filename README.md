# Minecraft Army Battles

Minecraft Army Battles is a NeoForge mod for creating armies of Minecraft-style soldiers and commanding them in single-player and multiplayer battles.

## Current build: Phase 2 foundation

- Minecraft: 26.4.1
- NeoForge: 26.4.1.3-beta
- Java: 25
- Gradle: 9.2.1 wrapper
- Current milestone: Basic Swordsman soldier

## Development

Requirements:

- JDK 25
- Git

Build:

```bash
./gradlew build
```

Run the development client:

```bash
./gradlew runClient
```

Run the development server:

```bash
./gradlew runServer
```

The initial Swordsman can be spawned for testing. Army ownership, commands, combat, and graphical interfaces are not implemented yet.

See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and [docs/ROADMAP.md](docs/ROADMAP.md).

## Install the prerelease

Install NeoForge 26.4.1.3-beta and Java 25 first. From the Minecraft instance directory on a client, or the server directory on a dedicated server, run:

```bash
mkdir -p mods && curl -fL 'https://github.com/HexaFault/MinecraftWars/releases/download/v1.0.0-beta.3/armybattles-1.0.0.jar' -o mods/armybattles-1.0.0.jar
```

Use the same JAR on the client and server. Both must run Minecraft 26.4.1 with NeoForge.

After installation, use this in a world with cheats enabled or as a server operator:

```text
/summon armybattles:swordsman
```

The Swordsman has 20 health, holds an iron sword, and wanders nearby. It does not attack or follow players yet.

## License

NeoForge `26.4.1.3-beta` is a beta release. The project license and copyright holder are pending approval.
