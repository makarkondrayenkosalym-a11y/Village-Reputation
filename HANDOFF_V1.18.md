# Village Reputation 1.18 — handoff

Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17

## Purpose

Version 1.18 makes settlement growth visible over normal play, improves the builder's work rate, speeds up the mod's custom childhood, and makes the lost-dog quest easier to encounter.

## Village expansion

- A village gets its first expansion check after 12,000 game ticks (half a Minecraft day).
- Further expansion slots are spaced 48,000 game ticks apart (two Minecraft days).
- The additional-building ceiling is now 80 instead of 24.
- The five-slot plan is three home slots, one farm/workplace slot, and one landmark slot. Across ten completed slots this is six homes, two workplaces and two landmarks, when materials, workers and valid sites are available.
- Homes and farm/workplace structures are scheduled as saved builder jobs. The existing per-village saved blueprint, target position, assigned builder, material payment and placement index are reused, so an in-progress job survives saving and reloading.
- If the builder or the required materials/site are unavailable, the manager falls back to one of the biome's existing vanilla farm, animal pen, stable or workstation structures. These fallback structures are placed immediately.
- Every biome still selects its own vanilla village structure pool. The extra fountain uses a biome-appropriate vanilla block palette.
- A fountain costs 30 stone or cobblestone from village stock. A hay stack costs 27 wheat and places three vanilla hay bales. No new blocks, items or registries are added.
- Paths from the village centre to new structures are now three blocks wide and only replace natural grass/dirt/coarse-dirt surfaces; they do not overwrite solid player blocks.

## Builder speed

- Builders now run their worker routine every 10 entity ticks instead of every 20.
- A work batch can place up to 48 blocks instead of 24 (up to 320 palette entries inspected per batch).
- Builder navigation speed is increased from 0.82 to 1.0.
- The construction schedule is controlled by the village expansion manager; builders no longer start an unscheduled new house from their individual tick loop.

## Villager age

- The mod's custom child age advances one year per two Minecraft days, reaching 18 in approximately 36 Minecraft days from age zero.
- At age 18, the adult scale returns to one year per 20 Minecraft days. Adult lifespan and elder pacing therefore remain unchanged.
- Existing saves are migrated safely: old elapsed time is applied using the previous scale before the new child scale begins. Existing residents do not suddenly gain years on update.
- Minecraft's own visible baby-to-adult growth remains vanilla; this change affects the mod's custom age used for adult milestones and social rules.

## Lost-dog quest

- The order-roll chance is increased from 1/10 to 3/10.
- Safe spawn-position search is increased from 48 to 160 attempts.
- The wolf remains a vanilla wolf and must spawn in loaded, safe terrain 18–34 blocks from the village centre. The task still requires the player to request a new village order when their previous order/cooldown allows it.

## Tests added/updated

- Village expansion interval, long-term cap, home/workplace/landmark distribution, and landmark alternation.
- Child maturation, adult age progression, child-to-adult time carryover, and negative elapsed-time handling.
- Lost-dog order-roll probability and spawn-attempt limit.
- Builder frequent-worker tick expectation.

## Manual in-game checks still required

The CI build cannot verify actual Minecraft world generation, terrain suitability, villager navigation or how the structures look in a live world. Test on a copy of the world:
1. Confirm a new project starts after the initial half-day delay and subsequent projects start roughly every two Minecraft days.
2. Check that houses visibly build block-by-block and that the builder reaches the site.
3. Check farm/workplace structures and biome-specific palette/vanilla template placement.
4. Check the fountain, hay stack, consumed shared-stock amounts and three-wide paths.
5. Check that no player buildings, chests, fluids, trees or existing POIs are overwritten.
6. Confirm a child reaches custom age 18 after about 36 Minecraft days, while adults still age at the old rate.
7. Request multiple village orders and confirm the lost-dog task is issued more often; verify the wolf can be found and returned.

Before installing, back up the world and replace the old JAR rather than keeping multiple versions in the mods folder.
