package com.villagereputation.quests;
public final class LostDogQuestPolicy {
    public static final int MIN_SPAWN_DISTANCE = 18;
    public static final int MAX_SPAWN_DISTANCE = 34;
    public static final int RETURN_PLAYER_RADIUS = 8;
    public static final int RETURN_DOG_RADIUS = 12;
    public static final int REPUTATION_REWARD = 8;

    public static boolean isValidSpawnDistance(double distanceSquared) {
        return distanceSquared >= (long) MIN_SPAWN_DISTANCE * MIN_SPAWN_DISTANCE
                && distanceSquared <= (long) MAX_SPAWN_DISTANCE * MAX_SPAWN_DISTANCE;
    }
    public static boolean isReturned(double playerToGiverSquared,
                                     double dogToGiverSquared, double playerToDogSquared) {
        return playerToGiverSquared <= (long) RETURN_PLAYER_RADIUS * RETURN_PLAYER_RADIUS
                && dogToGiverSquared <= (long) RETURN_DOG_RADIUS * RETURN_DOG_RADIUS
                && playerToDogSquared <= (long) RETURN_DOG_RADIUS * RETURN_DOG_RADIUS;
    }
    public static boolean isExpired(long currentDay, long expiryDay) {
        return currentDay > expiryDay;
    }
    private LostDogQuestPolicy() {}
}
