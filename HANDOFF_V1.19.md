# Village Reputation 1.19 — handoff

Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17

## Main change: mayor's building permit

The mayor no longer requires the player to complete a village task before selling a building permit.

To obtain the permit:
1. Have at least 61 reputation in that village (the check remains strictly greater than 60).
2. Have 10 emeralds in the inventory.
3. Crouch and right-click the village mayor. This permit interaction takes priority over unrelated active orders; the exact villager required by a find-person task remains interactable.

The mayor consumes 10 emeralds, records the permanent permit in village saved data, and confirms that the player may freely place blocks in that village.

The previous player persistent-data flag `vr_village_task_completed_<village id>` is no longer read or written. Older saves may still contain this obsolete flag; it is ignored. Finishing a find-person, supply or lost-dog quest is no longer required to buy the permit.

## Lost-dog task restored

The dog quest probability and search loop are restored to the pre-1.18 values:
- One result out of ten order rolls (10%).
- 48 attempts to find a safe loaded spawn location.

The dog quest has no relationship to mayor permit eligibility.

## Retained from 1.18

All 1.18 village growth and lifespan features remain in this branch:
- Expansion schedule: first project after the initial delay, then roughly one structure per two Minecraft days.
- Homes, work buildings, vanilla biome structure pools, fountains, hay stacks and three-wide roads.
- Faster builder work batches and navigation.
- Children mature to custom age 18 in about 36 Minecraft days; adult aging remains at the slower scale.

## Tests

- `VillageBuildingPermitPolicyTest` verifies that reputation above 60 and ten emeralds are sufficient to buy the permit without any quest-completion input.
- Tests verify the reputation threshold and emerald threshold.
- Lost-dog policy tests are restored to their original set.

## In-game validation

On a copy of the world:
1. Ensure reputation is at least 61 and carry 10 emeralds.
2. Do not complete any village order.
3. Crouch + right-click the mayor. The permit should be granted and 10 emeralds consumed.
4. Repeat with reputation 60: the mayor should refuse.
5. Repeat with only 9 emeralds: the mayor should request the missing emerald.
6. Confirm ordinary village orders and the original dog quest chance still work as before.

No live Minecraft session was run during this code change. CI verifies compilation and unit tests, not in-world interaction.
