# Minecraft Army Battles

Minecraft Army Battles is a NeoForge mod for creating armies of Minecraft-style soldiers and commanding them in single-player and multiplayer battles.

## Current build: Basic army battles

- Minecraft: 26.4.1
- NeoForge: 26.4.1.3-beta
- Java: 25
- Gradle: 9.2.1 wrapper
- Mod version: `0.0.1-beta.4` (unreleased source build)
- Current milestone: Swordsman teams, spawning, and basic orders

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

Press **G** in-game to open the Army Builder. Choose Red or Blue Team and a Swordsman count, then spawn the army. Spawned soldiers follow their owner by default.

See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and [docs/ROADMAP.md](docs/ROADMAP.md).

## Install the prerelease

The latest published prerelease is `v1.0.0-beta.3` and contains the Phase 2 Swordsman only. The army builder and commands described above are in the current source but are not yet included in a published release.

Install NeoForge 26.4.1.3-beta and Java 25 first. From the Minecraft instance directory on a client, or the server directory on a dedicated server, run:

```bash
mkdir -p mods && curl -fL 'https://github.com/HexaFault/MinecraftWars/releases/download/v1.0.0-beta.3/armybattles-1.0.0.jar' -o mods/armybattles-1.0.0.jar
```

Use the same JAR on the client and server. Both must run Minecraft 26.4.1 with NeoForge.

In the Army Builder, select a team and use:

- **Follow** sends that team back to its owner.
- **Hold Position** and **Stop Attack** cancel targeting and leave soldiers where they are.
- **Attack Enemy Team** orders them to attack the other team’s swordsmen.
- **Retreat** cancels the attack and sends them back to follow the owner.

The server validates requests and caps each player’s loaded soldiers using the server config `armybattles-server.toml` (default 32). This is an early prototype: only Swordsmen and two preset teams are available, and attack pursuit is limited.

## License

NeoForge `26.4.1.3-beta` is a beta release. The project license and copyright holder are pending approval.
