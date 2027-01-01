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

Each player owns one default army, identified by the player's persistent UUID. A future army UUID is stored separately so single-player and faction features can add multiple armies per owner later. Minecraft's persistent scoreboard team stores the army display name and color; each soldier is assigned to that team. Commands derive ownership from the authenticated connection and never trust a client-supplied owner or target.

## Persistence

Ownership, army identity, and orders persist with each soldier through entity save data. Army names and colors persist in the world's scoreboard data. The spawn cap counts loaded soldiers owned by the player; a persistent global army ledger is a future improvement for counting across unloaded chunks.

## Network model

Action payloads contain only an action and requested count. A separate validated settings payload lets a player change their own army name and palette color. The server derives ownership from the authenticated connection and validates the action, count, spawn limit, safe spawn location, command range, and current dimension before changing soldiers. The client renderer uses the synchronized scoreboard color for each soldier's health bar.
