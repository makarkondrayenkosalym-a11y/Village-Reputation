# Village Reputation 1.6

Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17

## Daily routine foundation

- Added deterministic daily routine phases using Minecraft world time: morning, profession-specific work, village meeting, leisure, home and sleep.
- Added child play and sleep periods.
- Profession-aware task labels cover farming, fishing, study, clerical work, butchery, masonry, shepherding, fletching, armour, weapons, tools, maps and leatherworking.
- Individual sociability affects the leisure task assigned to each resident.
- Mod-managed family interactions and socializing now respect the daily routine windows.
- The system deliberately leaves the vanilla Villager Brain in control of real job-site work, beds, panic and navigation.

## Compatibility and persistence

- No new mandatory VillageSavedData fields or world migration steps.
- Routine state is stored in each villager's persistent entity data and initialized automatically.
- Existing reputation, family, economy, events, guards, buildings, dialogue and travel systems remain in place.

## Validation

- Added unit tests for schedule boundaries, day wrapping, profession task mapping, child routines and social/family time windows.
- GitHub Actions clean build is the authoritative compile/test check. In-world Minecraft testing must still be performed separately.
