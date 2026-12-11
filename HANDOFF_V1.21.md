# Village Reputation 1.21 — handoff for another ChatGPT session

## Project
- Repository: `makarkondrayenkosalym-a11y/Village-Reputation`
- Current branch: `feature/v1.21-pleading-murder-reactions`
- Base branch: `feature/v1.20-village-chronicle-murder-reactions`
- Minecraft: 1.20.1
- Forge: 47.2.0
- Java: 17
- Mod version: 1.21
- Current source commit before this handoff: `3ed034c611229287aaabb9e695eaccfce17aed87`

## User request
Small edit to the v1.20 murder reactions: add frightened lines where villagers beg the player to leave them alive, plead for mercy, say they do not want to die, mention their family, and call for guards/help. Also, for every future development task, leave a handoff message with what was done, what remains, errors/known issues, and exact branch/context so another ChatGPT session can continue.

## Implemented in v1.21
1. Expanded `VillagerMurderReactionPolicy` with three reputation-specific sets of four pleas:
   - Reputation 71–100: shocked and pleading language that references the prior trust/friendship.
   - Reputation 31–70: frightened pleas to be spared, mentions of family and not wanting to die.
   - Reputation 0–30: desperate screams, requests not to be the next victim, and calls for the guard.
2. First time a frightened adult resident speaks while the killer is close, that resident is guaranteed to say a plea for mercy.
3. Later speech is varied: one in three subsequent lines is a plea; the rest are the existing reputation-aware shocked/angry reactions.
4. The killer is explicitly included in the recipients of the line even if slightly farther away than the general 28-block audience check. This ensures the first plea is actually shown to the player when they are within the flee/interaction radius.
5. The per-resident `vr_murder_has_pleaded` flag resets on a new murder-memory and is removed when the fear memory expires.
6. Existing 90-second fear memory, fleeing behaviour, reputation tiers and self-defence exception are unchanged.
7. Added unit tests for the three plea tiers, minimum line counts, and non-empty lines across reputation/variant ranges.
8. Version metadata changed to 1.21. README and this handoff/audit file updated.

## Main files changed
- `src/main/java/com/villagereputation/system/VillagerMurderReactionPolicy.java`
- `src/main/java/com/villagereputation/system/VillageSystems.java`
- `src/test/java/com/villagereputation/system/VillagerMurderReactionPolicyTest.java`
- `gradle.properties`
- `src/main/resources/META-INF/mods.toml`
- `README.md`

## Existing v1.20 behaviour retained
- Village chronicle: 4 event entries per page, up to 12 items, clickable event details and return/next/previous links.
- Event details are saved alongside headlines; old saves without details remain compatible.
- Witnessed player-caused villager death gives loaded registered residents an individual memory of the killer for 90 seconds.
- Residents flee when the killer is nearby and issue varied reputation-aware lines.
- Self-defence check remains before the murder-fear reaction.
- No new items, blocks, entities, textures, libraries or network packets are added by v1.21.

## Validation status
The final v1.21 GitHub Actions run should be checked for:
- `:compileJava`
- `:reobfJar`
- `:compileTestJava`
- `:test`
- `:build`
- successful JAR artifact upload

- Final workflow: https://github.com/makarkondrayenkosalym-a11y/Village-Reputation/actions/runs/48777337990
- Final workflow run ID: `48777337990` (build completed successfully).
- Built source commit: `3ed034c611229287aaabb9e695eaccfce17aed87`.
- Workflow artifact ID: `16519717699`.
- Artifact's internal JAR name: `village_reputation-1.21.jar` (438,615 bytes).
- Verified delivered JAR name: `Village-Reputation-1.21.jar`.
- SHA-256: `8749107dc0bc1fe6063e43ab83e90f97ab3545170f07b5d4ab95a59c9f30b98b`.
- Confirmed `META-INF/mods.toml` inside the JAR contains `version="1.21"`.
- CI completed: `:compileJava`, `:reobfJar`, `:compileTestJava`, `:test`, `:build`; `BUILD SUCCESSFUL in 26s`.
- No compile or automated-test errors remain in this source commit.
- Live Minecraft/world validation is still outstanding. Do not claim in-game validation unless it has actually been performed.

## Manual game checklist still required
Use a copied world.
1. Have reputation 71+ before the kill. Kill a registered adult villager where other registered residents are nearby. Approach them and confirm the first spoken lines include pleas such as “Пожалуйста, не убивай меня!”.
2. Repeat at reputation 31–70. Confirm villagers say they do not want to die, mention their family, and ask to be left alive.
3. Repeat at reputation 0–30. Confirm villagers shout for help, call for the guard, and beg not to be the next victim.
4. Stay near residents for several speech cycles and verify that pleas alternate with angry/shocked reactions instead of repeating one line constantly.
5. Verify the killer sees the first plea, including when standing at 29–36 blocks from the villager.
6. Leave the area and return before the 90-second memory expires; verify residents resume fleeing/reactions when the killer approaches.
7. Verify ordinary work/navigation resumes when the fear timer expires.
8. Verify self-defence still does not trigger murder-fear when the pre-existing attacker/time/reputation conditions are met.
9. Confirm the v1.20 chronicle remains accessible and old save data remains intact.

## Known limitations / remaining work
- The source build and JUnit tests cannot confirm the live Minecraft chat display or pathfinding; manual in-game validation remains outstanding.
- The murder memory only propagates to residents currently loaded and registered to the village. No unloaded chunks are forcibly loaded.
- Flee paths depend on available terrain and vanilla navigation.
- Only a witnessed player-caused villager death triggers the murder-memory behaviour; mob-caused deaths continue using ordinary mourning.
- Continue all further work from `feature/v1.21-pleading-murder-reactions`, not the v1.20 branch, unless deliberately starting a new release branch.
