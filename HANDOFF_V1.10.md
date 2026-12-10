# Village Reputation 1.10 — handoff

## Project and branches

- Minecraft 1.20.1 / Forge 47.2.0 / Java 17.
- Repository: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation
- Working branch: `feature/v1.10-village-economy`.
- Branch starts from v1.9 HEAD `b167e3e7ad621901e46a811f87b4057f2f852ac1`.
- PR #18 is intended to target `feature/v1.9-worker-focus-storage`; keep it draft/unmerged unless the user explicitly says otherwise.
- PR #17 (v1.9) and PR #16 (v1.8) remain separate. Do not merge either PR, modify `main`, reset old world data, or rewrite existing systems without permission.
- This is an incremental update. Existing VillageSavedData serialization, NBT worker state, village menu, social systems, building templates, repair builder, storage chests and old worker cargo remain.

## Work completed in this branch

### Wider mine entrance and gallery

- New constants set a target cross-section of 3 blocks wide and 3 blocks high.
- The miner checks three side-by-side floor lanes for safe natural support before clearing a segment.
- It clears only the ceiling and walking volume, retaining natural floor blocks; liquids, block entities, gravity blocks, unsafe space and POI checks are preserved.
- The new cross-section is cleared segment by segment as the miner follows the persisted route, so the entrance/gallery grows as the worker advances.
- The old route, one-chunk limit, route persistence and return path from v1.9 are retained. The approach is still a stair corridor with a widened cross-section, not a fully branched cavern system.

### Slower forestry and shared village stock

- Forester felling is now incremental: about one log per second (the job manager ticks every 20 entity ticks).
- The complete list of tree logs, current index, root and appropriate sapling species are saved in villager NBT. Felling pauses outside scheduled work hours and continues on the next shift.
- Log drops, sampled leaf drops and sapling rewards are added directly to the village's existing SavedData stock map and immediately appear in the existing Economy tab after normal village synchronization. New harvest does not wait for a marked chest.
- The forester plants saplings using stock already held by the village and consumes one saved sapling item when planting.
- Old cargo already present in a v1.9 save is still handled through the legacy marked-chest delivery path.
- Miner face ore drops and materials excavated to clear the wide tunnel are also added directly to village stock. Older saved miner cargo is not discarded and can still use the legacy chest-delivery path.

### House material economy

- One new house requires 20 oak planks OR 20 oak logs, plus 20 stone units.
- The stone requirement can be covered by stone and/or cobblestone together; wood types cannot be mixed to make the 20-unit requirement.
- If planks and logs are both available, planks are preferred.
- Automatically expanded village houses are filtered out until the village can afford the full cost. The mayor/player-house entry point uses the same material payment rule.
- The stock is deducted only for a house template after all site checks have passed. If placement returns false, the materials are refunded. Other non-house village building templates retain their existing free expansion behavior.
- Existing stock API and NBT persistence are reused; no new persistent VillageSavedData fields were introduced.

### Version

- Mod version changed from 1.9 to 1.10 in `gradle.properties` and `META-INF/mods.toml`.

## Automated checks

- GitHub Actions PR run **#343** (run ID `48595767592`) initially failed on attempt 1 because the Forge Maven metadata request for `org.apache.logging.log4j:log4j-core:2.11.+` timed out (`Read timed out`). No source-code error was reported by that run.
- Run #343 was rerun as attempt **2**. The retry completed successfully: Java/Gradle setup, `gradle --no-daemon clean build`, JAR artifact upload and all cleanup steps passed. The PR check is green on this attempt.
- The push workflow **#342** on the same branch HEAD `0dd99873b494ba210f4fbb474439a01e562992a2` had already completed successfully.
- Older red runs are historical and correspond to superseded commits:
  - #332: `VillagerJobsManager.java` used an invalid `sendParticles` overload for a block particle. Corrected in the following source commit; later build #341 and #343 retry passed.
  - #333, #334 and #335: newly added house-cost tests lacked static JUnit assertion imports. Corrected in commit `0fb64d446e3ea05f3acf64b3c9d6197cdbdd1737`; later builds #336/#337 and #341/#343 retry passed.
- A red run attached to an old commit remains red in Actions history; it does not represent the current branch once a later commit with the fix passes. Do not rerun old source commits unless specifically requested.
- The latest successful PR retry produced artifact ID `16431282172` (name `Village-Reputation-15553d87ec04c5ee6baddf432ef52f128ab3f133`). The earlier verified standalone v1.10 JAR and SHA-256 are retained above in the prior build record.
- No real Minecraft client/world test has yet been performed for the widened entrance, gradual felling, immediate stock credits or house material consumption.

## Known limitations and risks

- A 3×3 tunnel segment requires safe, natural support under all three lanes and all side lanes must remain in the entrance chunk. Uneven ground or unsafe blocks at the sides can make the worker reject a route; this needs in-game testing.
- The mine remains one chunk, and no chunk is force-loaded. It is not a huge cavern with multiple branches.
- The forest worker only harvests trees within the existing bounded tree collector (up to 48 connected logs). Oversized/partially unloaded/changed trees are skipped.
- One log is cut per approximately one second, so a 40-log tree can take around 40 seconds of active shift time, plus travel and leaves.
- Direct stock uses the existing per-item cap of 4096. If a log drop cannot fit, that log is not destroyed until stock capacity becomes available. If optional leaf drops are capped after the trunk has been felled, the worker leaves those leaves for vanilla decay and finishes the trunk task.
- The old cargo from previous versions may still require a marked chest; new stock credits do not.
- House cost uses 20 wood of one of the two allowed oak item types, plus 20 combined stone/cobblestone. If the intended interpretation should be strictly 20 `minecraft:stone` blocks rather than cobblestone, revisit this rule with the user.
- The current starter stock already includes 24 oak planks and 20 cobblestone, so a new village may already afford one house from its initial stock. This is consistent with the material gate, but is worth confirming as desired balance.
- The system has not yet been validated through an actual survival/in-game session, so navigation, template placement and persistence must be tested on a copy of a world.

## In-game test checklist

Test on a copy of a world, never the only save:

1. Observe the miner opening a clearly three-block-wide, three-block-high stair entrance and gallery. Confirm it retains a safe floor.
2. Test in uneven terrain, at a chunk edge, near water/lava, and when one side lane has gravel/sand or lacks natural floor support.
3. Watch the forester work on oak, birch and spruce trees. Confirm it removes logs one at a time, around one second apart.
4. Save/reload mid-tree and end a work shift mid-tree. Confirm it resumes at the saved log index and does not duplicate logs.
5. Confirm logs/leaves/saplings from forest work and ore/stone drops from mining immediately increase the village Economy stock list without needing a marked chest.
6. Confirm the forester consumes a sapling from stock when it replants and that the species matches the felled tree.
7. Give the village 20 oak planks + 20 cobblestone and confirm one house can be placed and the stock is reduced. Repeat with 20 oak logs + 20 stone.
8. Test insufficient wood, insufficient stone, mixed 10 planks + 10 logs, and a blocked/invalid building site. Confirm no material is lost.
9. Verify non-house expansion, building repair, jobs, social systems, old v1.9 saves and legacy cargo remain functional.

## Next steps

- Keep PR #18 in draft/open state until the user explicitly authorizes merging.
- The current 1.10 JAR has been built and verified from successful CI run #341; the checksum and artifact identity are recorded above.
- Playtest the checklist on a copied world and fix any AI/pathfinding, geometry, stock-sync or placement issues discovered.
- At the end of the next session, update this handoff with new HEAD, PR/CI status, artifacts, and remaining problems.

## Continuation rules

Continue from `feature/v1.10-village-economy` and the latest verified HEAD. Preserve the v1.9 base branch and PR #17. Do not merge PR #18, PR #17 or PR #16, and do not touch `main`, without explicit user permission. Always update this handoff at the end of each work session.
