# Villager Trade Control — Forge 1.20.1

Server-side Forge mod for individually locking trading interactions for vanilla villager professions and configured modded merchant entity types.

## Requirements

- Minecraft 1.20.1
- Minecraft Forge 47.x
- Java 17

## Commands (operator permission level 2)

Vanilla professions are separate command branches. Every command only changes the lock for the selected entities that actually have the named profession.

```mcfunction
/villagertrade farmer disable @e[type=minecraft:villager,distance=..8]
/villagertrade farmer enable @e[type=minecraft:villager,sort=nearest,limit=1]
/villagertrade librarian toggle @e[type=minecraft:villager]
```

Supported branches: none, armorer, butcher, cartographer, cleric, farmer, fisherman, fletcher, leatherworker, librarian, mason, nitwit, shepherd, toolsmith, weaponsmith.

## Modded merchant entity types

Edit `config/villagertrade-common.toml` after the first launch:

```toml
[custom_merchant_entities]
entity_ids = ["minecraft:wandering_trader", "examplemod:merchant"]

[blocked_interaction_sound]
enabled = true
volume = 1.0
pitch = 1.0
```

Control those entity types with `/villagertrade custom disable|enable|toggle <targets>`.

## Build

Java 17 and Gradle are used by the GitHub Actions workflow. Push to main or manually run the workflow from the Actions tab. Download the `VillagerTradeControl-Forge-1.20.1` artifact from the successful run and extract the JAR into your Minecraft `mods` folder.

## Notes

- Vanilla villagers share the entity type `minecraft:villager`; their profession is checked from VillagerData.
- The lock flag is stored per entity in Forge persistent data.
- The standard Forge entity interaction event is cancelled while locked; a vanilla villager rejection sound is played.
- Some custom modded merchants may bypass the standard interaction event and need mod-specific compatibility.
- This repository workflow has not yet been verified by a completed build.
