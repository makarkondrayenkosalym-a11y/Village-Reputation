# Village Reputation 1.11 — handoff

## Project and guardrails
- Minecraft 1.20.1, Forge 47.2.0, Java 17.
- Repository: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation
- Continue on branch `feature/v1.10-village-economy` (it now contains v1.11).
- PR #18 remains open/draft and targets `feature/v1.9-worker-focus-storage`. Do not merge it, PR #17/#16, or touch `main` without explicit permission.
- This is incremental. Preserve old VillageSavedData, villager NBT, social behavior, economy, schedules, storage, and old saves.

## Work in this session
### Mining
- Added a one Minecraft-day cooldown (`24,000` game ticks) after an existing mine becomes unusable/exhausted, instead of immediately clearing its route and searching a new shaft after a few seconds.
- Normal 8-block return trips continue using the same saved route while the target remains valid.
- No forced chunk loading added; old mines remain in the world.

### Death notice
- Death of a registered villager still updates population, drops old saved cargo, clears mayor status if needed, and removes the resident.
- Mourning is now directed to up to eight loaded residents around the village center, not only residents standing next to the death point. Players near the village center get a chat announcement. Miner deaths are identified as deaths in the mine.
- The death event releases an active construction job from a deceased builder so another builder can resume it.

### Houses and builders
- A settlement expansion check (every 6,000 game ticks) has a 1-in-5 chance to start a new home, if the village has a builder and can pay. Other non-house expansion behavior remains.
- A random unused vanilla house template for the local biome is selected.
- House job state is persisted in VillageSavedData: template ID, origin, center, block index, builder UUID, and paid material amounts. Missing fields load with defaults for old worlds.
- The builder walks to an approach point and places the template in batches of up to 8 blocks during work time. Task progress persists. A dead builder releases the assignment for another builder.
- On completion, the house is recorded as expanded, the path is extended, village news is added, players near the village get a chat announcement with XYZ coordinates, and villagers/playback receive celebration sounds and particles.
- House cost now accepts 20 of any single plank type OR 20 of any single log type (wood types cannot be mixed), plus 20 combined stone/cobblestone. Planks are preferred over logs if both are available.
- Non-house expansion remains on the former path. The old mayor-specific house path should be reviewed if later reactivated; it was not the main automatic house event path.

## Important implementation notes / risks
- Template blocks are decoded from StructureTemplate NBT and placed bottom-up in batches. Template block-entity NBT is restored after block placement.
- A new block placed by the player into an unfinished build site pauses the builder at that obstruction rather than overwriting it; remove the obstruction and the builder can continue.
- If the builder dies mid-build, the job is reassigned. The partial structure remains and already-paid materials are not charged again.
- The one-day miner cooldown controls new shaft spam per worker; test if one day is the right balance. It does not erase the old mine.
- Screenshot from 2026-12-10 shows detached terrain/large black void while in spectator mode. The code only clears a 3×3 walking cross-section per planned route cell; the image alone cannot confirm whether the black area is actual block removal or a spectator/chunk-render artifact. Recheck in Survival/Adventure on a copy of the world.

## Required in-game tests
Use a copy of the world:
1. Watch an exhausted miner finish its return trip and confirm it does not start another shaft for one in-game day; confirm it can reuse an active route during ordinary trips.
2. Check that the 3×3 mine cut is only along the saved route and that nearby terrain is intact; inspect the screenshot area outside spectator mode.
3. Wait through several village expansion checks with a Builder assigned and sufficient stocks. Confirm house chance, biome-appropriate random template, cost payment, builder path, gradual block placement, and task persistence after save/reload.
4. Put a block in an unfinished site; confirm the builder pauses and continues after the block is removed.
5. Confirm the finished-house chat message includes correct XYZ coordinates and party sounds/particles are audible/visible.
6. Test every available wood family: 20 planks or 20 logs of one type + 20 stone/cobblestone; test mixed wood types and insufficient stock.
7. Kill a miner far underground; confirm the village center mourns and players near the village receive the death message. Test a non-worker resident too.
8. Verify v1.9/1.10 saves, worker cargo, social behavior, repair tasks, and non-house expansion.

## CI / build status
- CI for the new commits must be checked after this commit; do not assume success until a current-head run completes.
- No live Minecraft game test was performed during this session.

## Continuation handoff
Read this file first. Continue from the current branch head. Update this document with the new head, CI result, any source-level compile fixes, and in-game test outcomes. Never merge PR #18 or modify `main` without direct user permission.
