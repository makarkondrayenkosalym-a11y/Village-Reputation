# Village Reputation 1.11 — handoff

## Project and guardrails
- Minecraft 1.20.1 · Forge 47.2.0 · Java 17.
- Repository: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation
- Continue on branch feature/v1.10-village-economy (current mod version 1.11).
- Current documentation HEAD: 5b3af502cec3c3eb06f886ac534929ec6272449a. Last audited source head: 8106c8655a09bdb541efbe402124f528ab0f06d8.
- PR #18: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation/pull/18
- PR #18 remains open/draft and targets feature/v1.9-worker-focus-storage. Do not merge it, PR #17/#16, or touch main without explicit permission.
- Incremental update only. Preserve existing SavedData, worker NBT, villager identity/relationships, dialogue, jobs, schedules, storage, and old saves.

## Read first
- Full audit and continuation log: AUDIT_LOG_V1.11.md
- It records confirmed fixes, CI history, remaining architectural risks and the in-game test checklist. Do not start by rewriting systems described there.

## 1.11 functionality already in branch
- Miner reuses the saved mine route for normal short trips. After the route is exhausted/unsafe/invalid, the miner returns and waits 24,000 game ticks (one Minecraft day) before searching for another shaft.
- Mining tunnel cross-section remains 3×3, one chunk/no force-load; screenshot from 2026-12-10 showed a black/void-like area near the mine in Spectator. Actual block removal versus chunk/spectator rendering still needs Survival/Adventure inspection on a copy.
- Death of a registered villager updates population/economy, drops saved worker cargo, clears mayor status if needed and triggers mourning. Miner death is announced as a mine death; loaded residents near the village center mourn, players within 128 blocks are notified.
- Random house construction: on a village expansion check every 6,000 ticks, 1-in-5 chance if a builder exists, site checks succeed and stock can pay. Random unused vanilla house template for local biome.
- Builder walks to site and places up to 8 template blocks per work tick bottom-up, including block-entity NBT. Build job (template/origin/center/index/builder/material cost) is saved in VillageSavedData. Another loaded builder can claim a job if old assigned builder died or is not loaded.
- Completed house is recorded, path extended, news/chat includes XYZ coordinates and villagers celebrate.
- House cost: 20 planks of any single wood type OR 20 logs of any single wood type, plus 20 combined stone/cobblestone. Different wood species cannot be mixed.

## Full audit fixes in this session
- Overflow-safe reputation, relationship and personal-trust changes; added unit tests for extreme integer values.
- Saved stock values and saved trade counters clamp to valid limits when old/modified world data loads.
- Network sync strings are bounded; warehouse and visited-village summaries truncate on whole lines so the menu pager does not receive partial item rows.
- Repair manager validates block support and placement result; refunds material and retains repair queue when placement fails.
- Event cleanup unregisters temporary lost-villager targets before discard, handles missing village records, checks pending time using consistent world clock, checks event dimension/expiry and successful block change for campfire/water-bucket event.
- Farm quest locates five real valid plots, plants transactionally and rolls back partial planting if placement fails; seeds are not charged on failure and are not duplicated back into stock after planting.
- Golem repair request only appears for a living damaged golem and revalidates health before accepting iron.
- Caravan reservation/delivery/return honors stock cap; cargo that cannot be accepted by destination or source drops by trader instead of disappearing.
- Fast-travel request stores origin dimension and village ID; final teleport revalidates origin dimension, destination village/realm, visit, 100/100 reputation and cooldown.
- Guard count now honors configured 1–16 cap (default 8). Tracking radius includes guards temporarily pursuing players, reducing duplicate guard spawns.
- Chest snapshots are tied to the exact ChestMenu instance; delayed close callbacks cannot apply old chest state to a different menu. Temporary building burst state is removed on logout.

## CI / build
- Latest source-head push #382 and PR #383 on 8106c8655a09bdb541efbe402124f528ab0f06d8: SUCCESS. ForgeGradle gradle --no-daemon clean build, JUnit and JAR upload all passed:
  - Push: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation/actions/runs/48614573931
  - PR: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation/actions/runs/48614586312
- Audit log commit 5b3af502cec3c3eb06f886ac534929ec6272449a and this handoff update are documentation-only. They may trigger a fresh CI run; verify the latest head's run before publishing another JAR.
- Historical #372–#379 failures correspond to superseded heads: TravelPacket missing ), then missing BlockState import in VillageEventManager. Both are fixed on current source. #380/#381 and #382/#383 completed successfully.
- CI is not a live Minecraft test.

## Remaining high-priority engineering risks
1. Stock provenance / physical chests: SavedData stock mirrors items in marked chests. Some consumers only decrement aggregate stock, while other code physically withdraws from a chest first. A virtual spend may leave the corresponding physical item in the chest, allowing resynchronization/duplication. Needs a planned inventory ledger or deferred physical-withdrawal design; preserve old world compatibility and open ChestMenu snapshots. Details and call-sites are in AUDIT_LOG_V1.11.md §7A.
2. Cleanup in unloaded chunks: event cleanup only finds loaded target entities/blocks. Cancelled/expired target NPCs, pillager, trader or campfire can survive if their chunk is unloaded at cleanup time. Design a deferred cleanup marker processed on chunk/entity load without force-loading. See audit §7B.
3. Warehouse UI sync summary is capped at 30,000 characters; very large modded stock with thousands of distinct item IDs may not all fit in one UI snapshot, although server SavedData is not deleted. Use server-side paged queries if this matters.
4. Actual 1.11 gameplay needs testing: mine geometry, house template building, pathfinding/reload/obstructions, guard pursuit/count, quests/cleanup, chests/stock, caravan overflow, fast travel and old saves. Full checklist in audit §8.
5. On abandoned house after path failure, refunded materials do not automatically remove every partially placed house block. Decide whether to roll back placed blocks or formalize an abandoned shell, and test before treating construction as final.

## Required in-game tests
Use a copy of the world:
1. Miner reuses same route during ordinary trips; after exhaustion returns and waits one Minecraft day. Inspect entire 3×3 mine beyond entrance and screenshot area outside Spectator.
2. With assigned Builder and sufficient resources, wait for a 20% roll; confirm biome-appropriate random template, cost payment, walking, gradual 8-block work ticks, correct coordinates and celebration.
3. Save/reload mid-build; ensure progress resumes without duplication. Kill/unload assigned builder and verify reassignment. Put player block into site and verify no overwrite.
4. Test single-wood costs by wood family and insufficient/mixed stocks. Check whether every accepted plank/log tag behaves as expected (bamboo planks included if the implementation's item tag includes them).
5. Kill miner far underground; verify death message, population decrease exactly once and village-center mourning.
6. Test physical chest/virtual stock interaction for every consumer; this is the primary unresolved economy risk.
7. Accept/decline/abandon/expire every event type with objective chunk loaded and unloaded; confirm no orphaned entities/campfires.
8. Test caravan full destination/source stock, trader death and timeout; verify no item loss or duplication.
9. Test fast travel across dimensions, when visit/reputation/cooldown changes during pending load, and safe landing.
10. Verify old 1.9/1.10 worlds: names, residents, family links, worker NBT cargo, settings, job assignments, old repairs and building history.

## Continuation order
1. Read AUDIT_LOG_V1.11.md.
2. Fix stock provenance first, with a backwards-compatible design and tests.
3. Add deferred event-target cleanup for unloaded chunks.
4. Add server-side paging for warehouse summary if required.
5. Playtest on copied world, record outcomes, then update this handoff and audit log.
6. Keep PR #18 open/draft; never modify main or merge PRs without explicit permission.
