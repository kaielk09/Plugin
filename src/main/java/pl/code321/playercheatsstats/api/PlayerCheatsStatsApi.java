package pl.code321.playercheatsstats.api;

import pl.code321.playercheatsstats.model.CheatSuspicionScore;

import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Read-only access, registered in Bukkit's ServicesManager. Futures complete off the main thread. */
public interface PlayerCheatsStatsApi {
    CompletableFuture<Optional<CheatSuspicionScore>> getScore(UUID player);
}