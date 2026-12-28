package nl.kmc.stats.store;

import java.time.Instant;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Where {@link nl.kmc.stats.service.AchievementService} keeps its data. Nothing here waits for the disk. */
public interface AchievementStore {

    CompletableFuture<Set<String>> unlockedBy(UUID player);

    CompletableFuture<Void> saveUnlock(UUID player, String achievementId, int eventNumber, Instant when);

    /** Lifetime counters (kills, games played ...) of a player. */
    CompletableFuture<Map<String, Integer>> countersOf(UUID player);

    CompletableFuture<Void> saveCounter(UUID player, String counterId, int value);
}
