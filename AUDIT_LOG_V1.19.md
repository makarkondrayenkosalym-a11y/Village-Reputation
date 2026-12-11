# Village Reputation 1.19 — audit log

## Change scope

- Removed the mandatory `vr_village_task_completed_<village id>` gate from `commissionMayorHouse`.
- Removed obsolete writes to that flag from find-person, supply-order and lost-dog completion flows.
- Removed the completion message that incorrectly told players a completed task was needed before approaching the mayor.
- Added a pure permit-purchase policy and unit tests.
- Restored the lost-dog probability and spawn search loop to the pre-1.18 behaviour (10% order roll, 48 attempts).
- Updated mod version metadata and README.

## Current permit rules

- An existing permit is still respected; it is not purchased twice.
- The player needs reputation strictly greater than 60 (minimum 61).
- The player needs 10 emeralds in inventory.
- The interaction remains Shift + right-click on the mayor.
- No active, recently completed, or historical village order is checked. Shift + right-click on the mayor is routed to permit purchase before unrelated dog, find-person or supply-order handlers; the exact target of a find-person order remains available.

## Compatibility

Old saves can retain the obsolete player persistent-data flag. It is not referenced by version 1.19 logic and has no effect. Existing permits remain stored in VillageSavedData and continue to work.

## Automated coverage

- Permit eligibility succeeds with reputation 61 and 10 emeralds.
- Reputation 60 is rejected.
- Nine emeralds are rejected; ten are accepted.
- The test API intentionally has no task-completion parameter, preventing accidental reintroduction of this prerequisite into the permit policy.

## Known limitations

- The mayor interaction still requires the mayor to be assigned and present in the village.
- The permit is village-specific.
- Live navigation/dialogue/interaction must be checked in Minecraft; CI does not launch a playable world.
