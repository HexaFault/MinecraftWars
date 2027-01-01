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

The initial prototype uses two fixed team identifiers (Red and Blue). Each soldier stores its owner UUID, team, order, and attack origin in entity data. Commands are scoped by the sending player's UUID and team; clients cannot submit an owner UUID or choose arbitrary entity targets.

## Persistence

Ownership and orders persist with each soldier through entity save data. The initial spawn cap counts loaded soldiers owned by the player; a persistent global army ledger is a future improvement for counting across unloaded chunks.

## Network model

The army action payload contains only an action, team identifier, and requested count. The server derives ownership from the authenticated connection and validates the action, team, count, spawn limit, safe spawn location, command range, and current dimension before changing soldiers.
