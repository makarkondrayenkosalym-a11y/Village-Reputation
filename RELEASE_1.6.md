# Village Reputation 1.6

Minecraft Java 1.20.1 · Forge 47.2.0 · Java 17

## Daily routine foundation

- Added deterministic daily routine phases using Minecraft world time: morning, profession-specific work, village meeting, leisure, home and sleep.
- Added child play and sleep periods.
- Profession-aware task labels cover farming, fishing, study, clerical work, butchery, masonry, shepherding, fletching, armour, weapons, tools, maps and leatherworking.
- Individual sociability affects the leisure task assigned to each resident.
- Mod-managed family interactions and socializing now respect the daily routine windows.
- The system deliberately leaves the vanilla Villager Brain in control of real job-site work, beds, panic and navigation.

## Compatibility and persistence

- No new mandatory VillageSavedData fields or world migration steps.
- Routine state is stored in each villager's persistent entity data and initialized automatically.
- Existing reputation, family, economy, events, guards, buildings, dialogue and travel systems remain in place.

## Validation

- Added unit tests for schedule boundaries, day wrapping, profession task mapping, child routines and social/family time windows.
- GitHub Actions clean build is the authoritative compile/test check. In-world Minecraft testing must still be performed separately.

## Additional simulation and safety fixes

- Evening family interactions can reunite close relatives over a wider radius while keeping ordinary social interactions local.
- Daily economy processing and public events now happen during meeting hours; informal gatherings happen during leisure time rather than the work shift.
- Raw wheat is converted to bread in groups of three before consumption; wheat is no longer treated as ready-to-eat food.
- Guard patrol destinations are checked for loaded chunks and safe surface positions.
- Repair cleanup marks invalid queue entries as saved, skips unloaded chunks during material searches, and does not take supplies from another settlement's residents.
- The repair queue now skips an unloaded first entry and can process the next repair whose chunk is already loaded, preventing queue starvation.
- Villager-related trade, assault, birth and protection events resolve against the registered settlement where possible; resident-to-village resolution also checks the current dimension.
- Extracted routine state handling into VillagerScheduleManager as the first step in separating responsibilities from VillageSystems.

- Added visible regional caravans using persistent wandering-trader entities. Up to two goods are removed from the source stock at departure and credited to the destination on arrival; source reserves and destination demand are respected. If a route expires or the trader is killed, cargo is returned to the source. A saved per-village dispatch day and active route ID/expiry prevent duplicate caravans after restarts or chunk unloads.
- Added pure transfer-policy tests for reserves, demand caps, balancing and invalid inputs.
- An active caravan ID now blocks a second dispatch until the original trader resolves delivery or return. An expired but unloaded trader is not mistaken for a missing trader, preventing duplicate cargo shipments.

- Added sibling-aware family recognition through shared parents. Strong family ties encourage evening reunions, but a serious negative relationship still takes precedence.
- Moved repair queue processing and material sourcing into VillageRepairManager, reducing responsibilities in VillageSystems.
- Completed caravan traders are discarded after delivery so persistent route NPCs do not accumulate in villages.

- Expanded non-food profession output: masons produce stone bricks, fletchers arrows, blacksmiths iron ingots, leatherworkers leather, shepherds wool, and librarians/cartographers paper. Three paper plus one leather are processed into a book.
- Food wellbeing now tracks edible production balance separately from stockpile consumption, so stored food buffers shortages without masking an ongoing production deficit.


## Multi-turn conversations and dialogue expansion

- Residents stop and face the player instead of walking away during a conversation. Their normal AI state is restored after the conversation ends.
- Conversations continue after each answer. The next menu appears after a 3-second pause; the player has 15 seconds to choose, and the whole interaction is capped at 90 seconds.
- Each menu has a fresh server-validated token, so old chat buttons cannot be reused to bypass the pause or repeat answers.
- Added selectable topics for well-being, village gossip, hobbies/free time, family, music and personal stories, with reputation-specific answers. At village reputation 30, the personal "How are you?" response can still be cold or dismissive.
- Added 120 profession-specific lines, expanding the 15 profession packs to 16–18 lines each, plus 32 resident personality details.
- Added 90 overheard background dialogue lines: two villagers can chat or argue as the player walks by. Pair and listener cooldowns limit repetition.
- The Russian resource now contains 2,627 lines across reputation, profession and background dialogue pools, with 2,090 unique strings and 21 reputation-tiered contexts.
- Conversation locks are released on timeout, excessive distance, player/villager death, logout, dimension changes, or stale entity reload. Orphaned locks are checked and recovered during resident processing; the resident's pre-conversation no-AI state is preserved.

## Reputation survival and progression

- Trading is blocked while village reputation is below 10. At 10, trading becomes available again, but low reputation still makes prices expensive.
- Expulsion now starts only below 5 reputation (1–4). Reputation zero remains the separate enemy state; reaching 5 stops the expulsion escort, while reaching 10 unlocks trade.
- Trade prices now improve in clear steps: normal prices at 50, then discounts at 60, 70, 80 and 90, with the strongest discount at 100.
- Added a food request to villager conversations. Residents may share food from the settlement's actual tracked stock, refuse, or have no food to spare. Requests are limited to once per villager per player per in-game day, so the mechanic cannot be farmed.
- Residents with reputation below 5 never share food; higher village reputation and personal trust improve the chance of help, and trusted residents may share two items.
- The reputation screen now explains the player's current benefit and the next milestone, including trade access, house permission, discounts, hero gifts and fast travel.
- Added regression tests for the 5/10 reputation boundaries and the revised trade-price curve.

## Expanded village contracts and rewards

- Replaced the short repetitive supply list with 50 distinct contracts across five reputation tiers (10 variants per tier).
- Contract themes include food supplies, village building materials, blacksmith fuel, guard equipment, caravan shipments, rare expedition materials and high-value trade deliveries.
- Mid-game contracts include the requested example: deliver 30 cooked porkchops and receive 2 diamonds plus reputation.
- Higher reputation unlocks larger orders and more valuable rewards, including diamonds, netherite scraps and netherite ingots. New players still receive useful starter contracts with bread, iron and building supplies.
- Completing a supply contract now grants its promised physical item reward as well as reputation and village-stock/economy benefits. If the inventory is full, the reward drops safely rather than disappearing.
- Contract category, requested stack, reward, reputation payout and remaining deadline are shown in the Orders tab.
- The system avoids issuing the exact same item-and-reward contract twice in a row. Existing active orders from older worlds remain completable; legacy orders without an item payout receive a small bread reward.
- Contract selection, tier coverage, reward scaling, deadlines and the 30-porkchop / 2-diamond example are covered by JUnit tests.
