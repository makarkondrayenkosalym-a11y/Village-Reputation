# Village Reputation 1.21 — audit log

## Change scope
Small extension of v1.20 witnessed-murder reactions: villagers now plead for mercy and ask the player to leave them alive.

## Code changes
- Added separate plea arrays for each reputation band in `VillagerMurderReactionPolicy`.
- Each band has four lines.
- High reputation lines are shocked, refer to trust/friendship and ask the killer to stop.
- Middle reputation lines explicitly ask to be spared, mention family and state the resident does not want to die.
- Low reputation lines are urgent, fearful and include calling for help/guards and begging not to be the next victim.
- The first time an adult resident speaks while the killer is nearby, the first line is always selected from the appropriate plea set.
- Later lines select a plea with probability 1/3 and otherwise use the existing angry/shocked line set.
- A per-resident NBT boolean prevents treating every scheduled line as the first plea. It resets when new murder fear is assigned and is cleared when the 90-second fear memory expires.
- Killer is explicitly included as a chat recipient even when at the edge of the 36-block fear radius; the ordinary audience remains limited to 28 blocks.
- Existing fear timer, flee logic, pre-kill reputation snapshot and self-defence handling were not changed.

## Tests added/updated
- Assert that high, medium and low reputation receive distinct plea wording.
- Assert at least four lines are configured per reputation tier.
- Assert normal reactions and plea variants always return non-empty text for every reputation from 0 to 100 and multiple variant indices.

## Compatibility
- No new blocks, items, entity registrations, assets, libraries, dependencies, packets or SavedData schema fields.
- Per-resident boolean is stored in existing entity persistent data.
- Mod version metadata bumped from 1.20 to 1.21.

## CI / runtime status
- Record the final successful GitHub Actions run ID, commit SHA, artifact ID, and JAR filename here once completed.
- Manual Minecraft validation is not part of CI and remains outstanding unless separately confirmed.

## Risks and manual checks
- Villager lines only reach the player when the player is alive/in the relevant audience rules; the killer is explicitly included while inside the existing fear radius.
- Fleeing uses vanilla pathfinding and can be obstructed by fences, walls, caves, or crowds.
- Residents in unloaded chunks do not receive murder memory until another system registers/loads them; this feature does not load chunks.
- Recheck high/middle/low reputation cases and the self-defence exception in a copy of the world.
