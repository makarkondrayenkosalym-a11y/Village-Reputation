# Village Reputation 1.20 — handoff

## Target
- Minecraft 1.20.1
- Forge 47.2.0
- Java 17
- Mod version: 1.20
- Branch: `feature/v1.20-village-chronicle-murder-reactions`
- Base: `feature/v1.19-mayor-building-permit`

## What changed

### 1. Village chronicle
The conversation option `Что нового в деревне?` now opens a clickable news browser instead of giving one vague line plus, occasionally, the newest headline.

- Four records per page.
- Up to twelve recent records (three pages).
- Each headline opens a detail view.
- Detail view has a clickable return link.
- Previous/next links are only shown when those pages exist.
- Commands are session-bound to the active villager conversation and an unguessable token. They validate the player, villager, village, dimension, range, token and expiration before displaying a page or detail. While browsing, each click refreshes a 60-second inactivity window; the whole conversation still has its existing 90-second cap. Old links stop working when the conversation advances or closes.
- A new `newsDetails` NBT list is persisted beside the legacy `news` list.
- Old worlds remain compatible: where an older save has headlines but no detail list, each detail falls back to contextual text generated from that headline. Existing village news is not wiped.
- Common event types have contextual detail text (caravans, public events, fires, attacks, missing residents/animals, village jobs/contracts, births, deaths, gifts, theft, growth and trade).
- Specific incident producers can supply their own detail text. Villager assault and death records now include names and what happened.

### 2. Murder reactions
When a player kills a registered villager and at least one villager witnesses the death under the existing witness check:

- All currently loaded registered residents in the same settlement receive a short-lived personal memory of the killer. Residents who are farther away keep this memory and react if the killer approaches later.
- For 90 seconds, residents within 36 blocks of the killer flee using their navigation and sprint. Their path updates periodically rather than every entity tick.
- Residents sometimes speak to nearby players while afraid. These lines vary and are based on the player's reputation **before** the murder penalty is applied.
- Reputation 71–100: shocked, reluctant-to-believe-it lines such as “Ты ведь не хотел его убивать?”
- Reputation 31–70: frightened warnings and demands that the player stay away.
- Reputation 0–30: openly hostile insults such as calling the player a murderer.
- Babies also receive the fear memory and run, but do not speak.
- The murder memory takes priority over ordinary job/social behaviour while the killer is close. Navigation-stuck recovery deliberately does not teleport residents during this fear period.
- Existing mourning after a resident death remains active.
- Existing self-defence exception remains: if the villager attacked the player first within the established one-minute window and reputation is at least 70, the death is treated as self-defence and the murder-fear reaction is not triggered.

### 3. Tests
Added policy tests for:
- Chronicle page counts and non-overlapping page boundaries.
- Useful descriptions for common event types.
- Reputation bands and sample reaction text for murder witnesses.

## Main files
- `VillageChroniclePolicy.java` — page sizing and headline-to-detail fallback.
- `VillageSavedData.java` — persistent detail list and compatibility loading.
- `VillagerConversation.java` — clickable journal page/detail commands and session validation.
- `VillagerMurderReactionPolicy.java` — deterministic reputation-based reaction selection.
- `VillageSystems.java` — records death context, gives loaded residents fear memory and drives flee/speech.
- `VillagerStuckManager.java` — avoids teleport recovery during active murder fear.

## Manual in-game checklist
Use a backup world.
1. Speak to an adult resident and choose “Что нового в деревне?”.
2. Confirm a chronicle page appears with clickable headlines, four per page at most.
3. Open an event, read its detail, then click “Вернуться к списку событий”.
4. Browse forward and backward; confirm next/previous links are only shown when applicable.
5. Exit/re-enter the world and reopen the chronicle; verify records and detail text persist.
6. Load an older world that has legacy news but no `newsDetails` data; verify the journal still opens and older entries get fallback details.
7. With a backup world, kill a registered villager while other villagers can see it. Verify loaded residents flee and periodically say different lines for roughly 90 seconds.
8. Test the same sequence with a high reputation score (at least 71 before the kill), an average score (31–70), and a low score (0–30).
9. Verify the pre-existing self-defence case: if a villager attacked first and the existing reputation/time conditions are met, residents do not treat the player as a murderer.
10. Confirm normal villager work and navigation recover after the fear timer expires.

## Limitations / cautions
- This is server-side behaviour and relies on residents being registered to a known village.
- The murder-memory propagation affects residents currently loaded in the same settlement area. Unloaded chunks are intentionally not loaded by this feature; villagers in unloaded chunks will not receive this particular memory.
- Fleeing depends on Minecraft pathfinding and available terrain. It is not guaranteed that every villager finds a completely separate escape route in crowded or obstructed areas.
- Only a witnessed player-caused death is handled by the new murder-reaction system. Mob-caused deaths still use the existing mourning/death chronicle behaviour.
- The source build and automated tests do not replace a live Minecraft world test.
