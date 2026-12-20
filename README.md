# Hard Life

A lightweight Minecraft **26.2** mod for **Fabric**. The mod targets both dedicated servers and clients.

## Planned gameplay

- An administrator starts the initial life selection.
- Each participating player receives a random starting amount from **2 to 7 lives**.
- Each death removes one life. At zero lives, the player is moved to Spectator.
- Players can transfer lives with `/life gift <number> <player>`; the sender must have enough lives.
- A Spectator can return only after another player gives them a life. Revival returns them to the main Overworld spawn.
- Donating lives with `/life gift <number> <player>` triggers a private animated ghost-style soul-transfer HUD for the donor and recipient, plus soul particles at both players.
- The **Hard Life Heart** item grants one life when consumed.
- Life data is stored with the save/world so it follows the world when copied to another server.
- A small public API/event surface is planned for a later companion Killer & Citizen mod.

## Project details

- Mod ID: `hardlife`
- Minecraft: `26.2`
- Loader: Fabric
- Language: Java
- Sides: Client + Server

## Build

Requires JDK 25 and Gradle 9.5.1 or compatible.

```bash
gradle build
```

The distributable JAR will be in `build/libs/`.

## Status

Initial project scaffold. Gameplay features are being implemented in small, testable stages; do not treat this initial commit as a playable release.
