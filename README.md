# DupeTest — Minecraft 1.21.1 Fabric

Server-side death-inventory recovery and anti-duplication test foundation.

## Build
- Minecraft Java 1.21.1
- Fabric Loader 0.16.5+
- Fabric API 0.102.1+1.21.1
- Java 21
- Run `gradle build`; GitHub Actions uploads the JAR as an artifact.

## Commands (available to normal players)
- `/geri` — show whether your own death snapshot exists.
- `/geri al` — restore your own snapshot once, preserving slot positions and item data.
- `/geri test` — safe replay-protection smoke check; does not clone items.

## Safety and current limitations
- The mod captures a copy of the player's inventory at death and clears it before vanilla death drops, avoiding two copies.
- A snapshot is consumed before restoration, so replaying the command cannot duplicate the same record.
- Recovery requires an empty inventory so every saved slot can be restored exactly.
- Records are currently held in server memory and are lost on restart.
- The graphical death-history menu, player-head/killer/date display, persistent storage, and full shulker-content verification are not implemented yet.
- This project intentionally does not provide an unlimited item-cloning mode on public servers. For anti-dupe testing, use the safe replay check on a private test server.
