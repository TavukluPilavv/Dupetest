# DupeTest — Minecraft 1.21.1 Fabric

A controlled death-inventory recovery test mod for an owned test server.

## Target
- Minecraft Java 1.21.1
- Fabric Loader 0.16.5+
- Fabric API 0.102.1+1.21.1
- Java 21

## Current development status
- [x] Fabric project scaffold
- [x] GitHub Actions build workflow
- [x] Capture a copy of a player's inventory when they die
- [x] Initial `/geri` command
- [ ] Death-history GUI with player head and killer/date details
- [ ] Exact slot preview, including item metadata and shulker contents
- [ ] Recovery button and server-side inventory validation
- [ ] Persistent death records and configurable retention
- [ ] Admin-only repeat-restore test switch, disabled by default

The repeat-restore test is intended only for the owner's isolated test server. Normal player recovery will not duplicate items.
