# Village Reputation 1.18 — audit log

## Change scope

Changes are limited to village expansion planning/placement, builder scheduling and work batches, custom villager aging, lost-dog quest offer probability, tests, version metadata and documentation. No new Forge dependency, registry entry, block, item or entity type was added.

## Implemented safeguards

- Expansion placement uses loaded chunks only. It does not force-load chunks.
- Expansion candidates must have flat, natural ground, clear build volume, no nearby living entity and no nearby village POI. Existing expanded-building spacing is respected.
- Existing solid blocks and trees are not replaced by the widened road routine; only grass block, dirt and coarse dirt are converted to dirt path.
- Builder construction remains saved per village and is resumed by the assigned builder. Existing player-block obstruction handling and retry delay remain active.
- New manual features are vanilla-only: a fountain uses stone-family blocks/water; a hay stack consumes 27 wheat and uses hay blocks.
- A fountain consumes 30 stone or cobblestone from village stock. A hay stack is not placed if the village lacks 27 wheat.
- Home/workplace construction uses the existing house material payment rule: 20 planks of one type or 20 logs of one type, plus 20 stone/cobblestone combined. If resources are absent, it does not start a saved build job.
- The five-slot distribution is an intended schedule, not a guarantee of six completed homes in every 20-day window. Missing resources, no assigned builder, non-flat terrain, unloaded chunks or blocked navigation can cause a fallback structure or a skipped attempt.
- The building limit is raised to 80 additional structures. It is finite and prevents unlimited expansion.
- Child age reaches 18 on the faster two-day scale; adult age continues to use the previous 20-day scale. Old saves are version-migrated without applying the faster child pace retroactively.
- Lost-dog quest chance is 30% of the ten order rolls (rolls 2, 3 or 4). If no safe loaded spawn site is found after 160 attempts, the quest still safely falls back to an ordinary supply contract.
- The builder's job routine runs more frequently and processes larger bounded batches. The per-batch upper bounds remain finite (48 placed blocks, 320 inspected blueprint entries).

## CI and manual validation

A successful CI workflow run is required before calling the JAR build verified. The automated build checks compilation, JUnit tests, packaging and uploads the JAR artifact. A live Minecraft server/client session is still needed to verify the visual and navigation behaviour described in HANDOFF_V1.18.md.

## Known limitations

- The biome-specific building options are the vanilla structure templates already available in Minecraft 1.20.1; the mod does not add custom house models.
- The builder can only work while the village and its required structure site are loaded.
- Very steep, wooded, wet, occupied or player-built terrain can reject a site. In that case the manager tries another candidate or falls back to a different vanilla structure.
- The custom age system is distinct from Minecraft's native baby entity timer. Native baby visuals and vanilla growth are unchanged.
- The dog quest still obeys the player's existing active-order and cooldown rules.
