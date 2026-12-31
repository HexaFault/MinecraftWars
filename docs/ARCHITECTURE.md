# Architecture

## Runtime boundaries

- `common` code defines identifiers, shared data, registry declarations, and server-independent rules.
- `server` code owns soldiers, armies, commands, combat, validation, and persistence.
- `client` code owns key bindings, screens, input, and rendering.

The server must remain authoritative. Clients send requests; they never apply ownership, damage, spawning, or combat decisions locally.

## Package layout

```text
com.minecraftwars.armybattles
  ArmyBattles.java
  army
  client
  config
  entity
  network
  server
```

## Core ownership model

An army is identified separately from its owner UUID. The initial ownership model supports player owners. The package layout reserves an extension point for faction owners and alliances.

Each soldier stores a persistent owner UUID and army identity. Friendly checks use army identity and future faction/team relationships; they must never rely on client data.

## Persistence

Persisted player ownership and army data will use NeoForge-supported world and saved data APIs. Soldier entity NBT will contain only entity-specific persistent state; durable army membership should remain centralized so ownership survives restarts and chunk unloading.

## Network model

All future payloads use NeoForge custom payload APIs and contain only necessary action data. The server re-resolves players and entities, validates distances and limits, and rejects stale or unauthorized targets.
