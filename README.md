# Faction Territory Connector

Forge mod for Minecraft 1.20.1 that shows MineColonies cities and Recruits faction land on Xaero's maps, and lets faction
leaders claim land there.

## Build
Run `./gradlew build` with Java 17. The mod ends up in `build/libs/`.

## Releasing
GitHub Actions builds every push; the jar is attached to the run as `mod-jar`. To release a version:

1. Set `mod_version` in `gradle.properties` and push it to `main`.
2. Tag that commit with the same version and push the tag: `git tag vX.Y.Z && git push origin vX.Y.Z`.

The build then creates a GitHub release with the jar attached. It fails if the tag and `mod_version` differ.

## Protection
- Create machines (drills, saws, harvesters, ploughs, rollers) can't touch claimed land unless they stand on, or were assembled on, land of the same faction.
- Protection only counts in the overworld, where the claims are. Recruits alone also protected the same coordinates in the Nether and the End.

## Sieges
Recruits decides when a siege starts and ends. This mod makes defenders slow the capture down: its speed is multiplied by attackers / (attackers + defenders). Allies of the defenders count, villagers and citizens don't.
