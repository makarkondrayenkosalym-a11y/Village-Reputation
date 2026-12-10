# Village Reputation 1.7
Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17

## What's new

- Adult villagers who are genuinely unemployed (vanilla profession minecraft:none) can become miners, foresters or builders. Children, nitwits and already-employed villagers are not reassigned.
- One worker per role is assigned in villages with 6–17 residents; villages with 18 or more can have up to two per role. Assignments are saved in the village's SavedData.
- Jobs reuse vanilla profession appearances: miner = toolsmith, forester = fletcher, builder = mason. No custom skins or GeckoLib dependency is required. Workers display their resident name and job title above their heads and hold a matching tool.
- Miners collect accessible vanilla stone/deepslate variants and vanilla ore blocks. They only search already-loaded chunks and only pick a reachable position. They do not tunnel deep underground or force-load chunks.
- Foresters fell bounded, connected trees and carry their drops. They can plant saplings found in their own cargo on suitable nearby ground. Trees beyond the safety bounds are left intact.
- Hold Shift and right-click a chest with an empty main hand to mark or unmark it as a village warehouse. Up to eight chests can be registered per village. Workers never deposit into an arbitrary player chest.
- Each worker has a saved nine-slot cargo. Items remain on the villager until a marked chest is reachable and has space. Delivered items are also added to the village's resource stock. If a worker dies, the cargo is dropped as items once.
- Builders can physically walk to queued damaged blocks and restore allowed block types using village stock or marked warehouse resources. The previous automatic repair remains as a fallback whenever no builder is actively handling the task.
- Worker tasks respect the shared village restoration toggle. Village schedules show mining, forestry and building activity.

## Known limitations

- Miner work currently covers reachable exposed blocks in loaded chunks; a true underground mine, tunnel layout, support system and safe return route are not implemented yet.
- The forester uses a bounded vanilla-tree detector; unusual modded trees and oversized tree structures are intentionally skipped.
- A forester can replant only if a sapling has actually dropped into its cargo and a suitable free location is found.
- The builder repairs existing queued damage only. New houses, blueprints, plot selection, construction stages and worker-carried building materials are planned for a later update.
- Storage is manually registered; automatic warehouse discovery, a storage UI and status indicators are not included yet.
- This build has passed the repository's automated Gradle build and unit tests. It has not yet been play-tested in a live Minecraft world.

## Suggested in-game verification

1. Create or load a village with at least six residents and wait for the next assignment check.
2. Confirm one adult unemployed villager receives each worker role and that already-employed villagers / children keep their existing status.
3. Shift-right-click a chest with an empty hand; confirm the success message. Shift-right-click it again to unmark it.
4. Put nearby accessible stone/ore blocks and a tree outside the village center; observe workers approach, gather and return to the marked chest.
5. Check that items appear both in the chest and in the village resource stock, and that cargo survives a save/reload.
6. Break a supported village block with restoration enabled; confirm the builder walks to the location and repairs it. Repeat with restoration disabled.
7. Test a full chest, missing chest, unloaded chest chunk, a worker death with cargo, a village below six residents, and a village with 18+ residents.
