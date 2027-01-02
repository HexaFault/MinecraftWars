# Minecraft Army Battles

Minecraft Army Battles is a NeoForge mod for creating armies of Minecraft-style soldiers and commanding them in single-player and multiplayer battles.

## Current build: Basic army battles

- Minecraft: 26.4.1
- NeoForge: 26.4.1.3-beta
- Java: 25
- Gradle: 9.2.1 wrapper
- Mod version: `0.0.1-beta.7`
- Current milestone: Army roster, equipment loadouts, and team management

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

Press **G** in-game to open the Army Builder. Set your army name and color, save it, choose a Swordsman count, and spawn your army. Each player owns one army; soldiers follow their owner by default and show the army color in their health bar.

See [docs/DEVELOPMENT.md](docs/DEVELOPMENT.md), [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), and [docs/ROADMAP.md](docs/ROADMAP.md).

## Install the prerelease

The latest prerelease is `v0.0.1-beta.7`. It adds soldier management and renaming, the Army Chest, spawn loadouts, bulk equipment editing, and persistent army teams with team-specific orders. Earlier prereleases remain available for rollback.

Install NeoForge 26.4.1.3-beta and Java 25 first. From the Minecraft instance directory on a client, or the server directory on a dedicated server, run:

```bash
mkdir -p mods && curl -fL 'https://github.com/HexaFault/MinecraftWars/releases/download/v0.0.1-beta.7/armybattles-0.0.1-beta.7.jar' -o mods/armybattles-0.0.1-beta.7.jar
```

Use the same JAR on the client and server. Both must run Minecraft 26.4.1 with NeoForge.

In the Army Builder, use:

- **Follow** sends your army back to you.
- **Hold Position** and **Stop Attack** cancel targeting and leave soldiers where they are.
- **Attack Other Armies** orders them to attack other players’ swordsmen.
- **Retreat** cancels the attack and sends them back to follow the owner.

The server validates requests and caps each player’s loaded soldiers using the server config `armybattles-server.toml` (default 50). This is an early prototype: only Swordsmen are available, and attack pursuit is limited.

## License

NeoForge `26.4.1.3-beta` is a beta release. The project license and copyright holder are pending approval.
