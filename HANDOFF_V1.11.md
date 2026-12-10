# Village Reputation 1.11 — handoff

## Project and guardrails
- Minecraft 1.20.1 · Forge 47.2.0 · Java 17.
- Repository: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation
- Continue on branch `feature/v1.10-village-economy` (current mod version 1.11).
- PR #18: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation/pull/18
- PR #18 remains open/draft and targets `feature/v1.9-worker-focus-storage`. Do not merge it, PR #17/#16, or touch `main` without explicit permission.
- This is an incremental update. Preserve existing SavedData, worker NBT, villager identity/relationships, dialogue, jobs, schedules, storage, and old saves.

## Changes in 1.11

### Mine behaviour
- When a previously saved mine route becomes exhausted/unsafe/invalid, the miner returns and waits **24,000 game ticks (one Minecraft day)** before looking for a new shaft. This prevents a miner from immediately starting another shaft after the old one is finished.
- Ordinary 8-block trips reuse the same saved route while the target remains valid; the route is not erased between routine trips.
- Old mine excavations are not deleted. Chunk loading remains bounded; no force-loading added.
- Needs in-game testing: check return path and whether a one-day cooldown is a good interval. The screenshot from 2026-12-10 shows detached-looking terrain/black void near the mine while in Spectator mode. The image alone cannot confirm if it is block removal or a chunk/spectator rendering artefact; inspect the same area in Survival/Adventure on a copy of the world.

### Death and mourning
- A registered villager death still drops saved cargo, adjusts population/economy, clears mayor status if relevant, and unregisters the resident.
- Mourning targets loaded residents around the village center (up to 8, plus nearby death-area residents as fallback), rather than only residents right beside the death point.
- Players within 128 blocks of the village center receive a chat announcement. Miner deaths are identified as deaths in the mine. Villagers get mourning sound/particles.
- If the builder assigned to an unfinished house dies, the job is released.

### Random gradual house construction
- On a village expansion check (every 6,000 game ticks), a **1-in-5 chance** starts a new residential house if a live assigned builder exists, site checks succeed, and the shared stock can pay.
- The system chooses a random unused vanilla village house template for the local biome. Other non-house expansion still uses its existing path.
- The builder walks to the selected site and places up to **8 template blocks per work tick**. It uses the original vanilla structure template blocks, bottom-up, including block-entity NBT, rather than a crude generated box.
- The house job is persisted in VillageSavedData: template ID, origin, center, next block index, assigned builder, and the exact materials paid. Old saves load the missing fields with empty/default values.
- If the assigned builder dies or is no longer loaded, another loaded builder may claim the saved construction job. If a player places an unreplaceable block into the site, the builder pauses rather than overwriting it; remove the obstruction for the job to continue.
- Completion records the building and extends the path. The village news and chat announcement include the XYZ coordinates; villagers celebrate with sounds, fireworks/hearts particles.
- House cost: **20 of any one plank type OR 20 of any one log type**, plus **20 combined stone/cobblestone**. Example: 20 spruce planks or 20 birch logs. Different wood species cannot be mixed to make up 20. Planks are preferred if both categories are affordable.

## CI / build
- First v1.11 PR run #353 and push run #352 failed on commit `9d90d7115563cebff926b6072ec49c9ff7b8f9af` due to the two-argument `ListTag.getList` call in structure palette decoding. Fixed in commit `b34669b22e0abe9d28ee45082f792904849e63a4` using the 1.20.1 API.
- Build #354 on `b34669b22e0abe9d28ee45082f792904849e63a4` succeeded, including `gradle clean build`, JUnit and JAR upload. PR run #355 on that same head also succeeded.
- Latest push workflow **#356** on current source head `cbd55cd5cb18d9199c95568d34ad015d4a68c1f5` completed **SUCCESS**: ForgeGradle build, tests and JAR upload.
- The most recent doc-only handoff update may trigger another push check; if so, confirm that check before claiming it passed.
- CI does not replace Minecraft gameplay tests.

## Required in-game tests
Use a copy of the world, not the only save:
1. Check that the miner reuses one route during ordinary trips and waits one Minecraft day before starting a replacement mine after exhaustion.
2. Inspect the 3×3 mine excavation beyond the entrance; ensure no giant terrain deletion. Revisit the screenshot area outside Spectator mode.
3. With a Builder and enough stock, wait through expansion checks. Confirm the 20% roll, biome-appropriate random template, cost payment, walking to the site, and gradual block placement.
4. Save/reload mid-build; ensure the builder resumes at the saved index. Kill/unload the assigned builder and verify reassignment.
5. Put a block into a planned site and verify the worker pauses, then continues after the obstruction is removed.
6. Confirm the completion chat text contains correct XYZ, village news updates, and celebration is visible/audible.
7. Test a single wood family at a time: oak, spruce, birch, jungle, acacia, dark oak, mangrove, cherry, bamboo planks; logs where the template cost is allowed. Confirm mixed types are not combined and insufficient stock does not start a build.
8. Kill a miner far underground; confirm the death announcement reaches players near the village and loaded residents around its center begin mourning.
9. Recheck old 1.9/1.10 saves, old worker cargo, repairs, social behavior, and non-house expansion.

## Continuation
Read this file first. Continue from current branch head; keep PR #18 open/draft. Update this handoff with new source head, CI, artifact, and in-game test results. Never merge PR #18 or modify `main` without direct user permission.
