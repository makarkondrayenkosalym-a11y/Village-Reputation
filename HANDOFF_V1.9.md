# Village Reputation 1.9 — handoff

## Project and branches

- Minecraft 1.20.1 / Forge 47.2.0 / Java 17.
- Source repository: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation
- Working branch: `feature/v1.9-worker-focus-storage`.
- PR #17: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation/pull/17
- PR #17 targets `feature/v1.8-safe-mining-forestry` and is intentionally kept as a draft.
- PR #16 (1.8) remains open and separate. Do not merge either PR or change `main` without the user's permission.
- 1.9 builds on 1.8; it is not a rewrite. Existing VillageSavedData, worker cargo, marked storage chests, villager jobs, social systems and village menu are retained.

## Work completed in 1.9

### Worker focus, tools and warehouse

- Miners and foresters cannot be pulled into player conversations during their scheduled work hours. A conversation already open when the shift begins is closed cleanly, releasing the villager's AI lock. Conversation remains available outside the shift.
- Miner pickaxe, forester axe and builder shovel receive the Unbreakable NBT property.
- The V menu's Economy tab shows a paginated list of positive stock entries with localized item names and counts. It reads the existing village stock map; stock is synchronized through the existing village packet. Existing SavedData serialization and the short stock summary remain.
- The warehouse list and physical marked chests are two existing parts of the same stock/delivery design; no replacement inventory was introduced.

### Miner improvements

- New mine surface candidates are 44–72 blocks from the village center. A candidate and each tunnel step must be at least 12 blocks from village POIs.
- Search only examines loaded chunks and path-reachable candidates. It never forces chunks to load.
- The access staircase can descend 4–10 steps, while retaining checks for natural solid floor, headroom, fluids, gravity blocks, block entities and POIs.
- The miner progressively extends a horizontal gallery from the staircase. The route can grow to 24 extra cells, for 35 saved route cells maximum, and remains inside one chunk.
- Direction, route, target, progress, trip count, torch attempts and exhausted state are saved in the worker's persistent NBT.
- After each return to the marked storage, the miner can reuse the same staircase and gallery instead of searching for a fresh mine.
- At the face, the miner scans a bounded 3×3×2 area for a same-family connected vanilla ore vein, with a limit of eight ore blocks, and also mines the block needed to advance the tunnel. It does not deliberately mine the floor.
- A trip ends after about eight mined blocks, when cargo triggers delivery, or when the shift ends. The miner retraces the saved path.
- Wall torches are placed at intervals of four route cells and at the current working face. A floor torch is a fallback. Each torch consumes one `minecraft:torch` from the village stock and calls SavedData dirty marking.
- Legacy 1.8 routes without a separate saved direction infer it from their first stair step.

## Automated checks

- GitHub Actions run #325 on the implementation commit `204fc15ad1ee310570a31ada6588cf06325e1791` completed successfully: `gradle clean build`, Java compilation, test compilation, JUnit, and JAR packaging.
- The latest PR/branch head may be newer because of documentation/handoff commits. Check PR #17 for its authoritative current HEAD and latest Actions status.
- A built 1.9 JAR was produced by CI for run #325. Download the latest artifact attached to PR #17's latest successful Actions run, rather than reusing an older 1.9 JAR.
- Automated success is not a substitute for in-game testing.

## Known limitations and risks

- No real Minecraft client/world test has yet been performed for the new mine route, torches or mine reuse.
- Mine route is deliberately limited to one chunk. At a chunk edge the miner returns and marks that mine exhausted; it must find another suitable site.
- Finding a distant mine requires already-loaded terrain 44–72 blocks from the village. Low render distance or unloaded outer chunks can make the worker wait for another search cycle.
- Torch placement requires available village stock. When stock is zero or no safe wall/floor support exists at a cell, no torch is placed; the failed attempt at that route index is not retried.
- The delivery system still depends on a marked storage chest with free space. If none is registered, cargo stays in the worker rather than being silently discarded.
- Two miners in a large village do not yet reserve distinct mine sites and may choose overlapping nearby sites.
- Ore collection is intentionally vanilla-only and bounded. It does not scan arbitrary modded ore tags or create branches / cross-chunk tunnels.
- An unusually blocked or changed path may still prevent a worker from reaching a waypoint; the existing return logic tries earlier reachable waypoints but this needs in-game validation.

## In-game test checklist

Test on a copy of an existing world, not the only save:

1. Verify the miner chooses an entrance visibly away from beds, doors and workstations (at least about 44 blocks from village center).
2. Observe the staircase reaching stone, then the horizontal gallery extending over multiple blocks.
3. Confirm torches appear along the entrance and reduce village torch stock by one per placed torch.
4. Mine an exposed vanilla ore vein and confirm drops enter the villager's saved cargo without breaking the floor.
5. Let the miner reach the trip limit or fill the cargo; confirm it walks back along the same route and delivers to the marked chest.
6. Start the next work cycle; confirm it returns to the same entrance and continues the gallery rather than creating a new shaft.
7. Test a chunk boundary, unavailable torch stock, a full storage chest, and a shift ending while underground.
8. Test a world with a worker who already had an active 1.8 saved mine route; verify direction inference and safe return.
9. Confirm player conversations with miners/foresters remain blocked during the shift and work normally outside it.

## Useful next tasks

- Test on a real save and fix any navigation/torch-placement issues found.
- Add mine-site reservations if a village has more than one miner.
- Consider a controlled cross-chunk mine expansion only after the current single-chunk return loop is proven stable.
- Extend forest restoration and planting, then add blueprint-based new-house construction without changing the existing repair builder.
- Test multiple workers in one settlement for path contention and tick cost.

## Continuation rules

Keep work on `feature/v1.9-worker-focus-storage` or create a clearly named follow-up branch from its latest HEAD. Do not rewrite the project, do not reset existing world data, do not merge PR #16 or #17, and do not modify `main` without explicit user approval. At the end of each work session, update this handoff with what changed, current HEAD/PR, CI outcome, remaining errors and next test steps.
