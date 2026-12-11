# Village Reputation 1.20 — audit log

## Change scope
Reviewed the existing village news persistence, villager chat flow, death handler, mourning behaviour and path-recovery manager before modifying them.

### Chronicle
- Added deterministic page policy: 4 records per page, no more than 12 records shown.
- Added detail text parallel to the legacy headline list.
- Saved detail strings to a separate `newsDetails` NBT list.
- Added a backward-compatible loader. Old worlds without that list retain their existing headlines and receive generated detail text.
- Added session-bound clickable `/villagechat news` and `/villagechat newsdetail` actions.
- Validates conversation target, token, active dimension, player/villager distance, village registration and session expiry.
- Closes old chronicle commands when the player advances the conversation or the conversation is cleared.
- Added contextual fallback descriptions for common event categories.

### Murder reactions
- The existing death system already recorded resident losses and triggered mourning, but it reused generic assault dialogue for a murder.
- Added a separate murder-memory state with the killer UUID, village ID, pre-penalty reputation and expiry.
- The event assigns this memory only to currently loaded registered residents from the same village. It does not force chunk loading.
- Villagers flee and may speak while the killer is nearby. The reaction policy uses the reputation snapshot from before the death penalty.
- Children can flee but do not speak.
- Existing witnessed-death and self-defence checks were retained.
- Stuck recovery now skips villagers during the active murder-fear interval so it does not immediately cancel their escape path.

## Automated checks added
- Chronicle: page counts for empty, one-page, multi-page and capped histories.
- Chronicle: range validation for page contents.
- Chronicle: meaningful fallback text for common event types.
- Murder reactions: high-reputation “maybe it was an accident” dialogue.
- Murder reactions: mid/low-reputation fear and hostility bands.
- Murder reactions: all reputation values and several variant indices return a valid non-empty line.

## Review notes
- No new items, blocks, entities, textures, libraries or network packets were introduced.
- Dialogue resource structure and its existing line-count tests were left unchanged.
- Existing mourning logic remains in place.
- Existing self-defence exception is still checked before the new murder reaction call.
- Journal history remains capped to the existing 12-entry model; it is not an unlimited archive.

## Required manual validation
The following cannot be confirmed by unit tests alone:
- clickable chat links and navigation in the Minecraft client;
- persistence through an actual save/reload cycle;
- pathfinding/fleeing behaviour in houses, caves, fences, crowded streets and different terrain;
- simultaneous mourning and fear behaviour;
- the visual/chat result for each reputation band;
- compatibility with a real world from v1.19.

Do not consider the work fully validated in-game until this checklist is performed on a copied world.
