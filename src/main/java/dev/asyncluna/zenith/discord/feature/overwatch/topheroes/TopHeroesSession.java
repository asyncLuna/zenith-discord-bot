package dev.asyncluna.zenith.discord.feature.overwatch.topheroes;

import dev.asyncluna.zenith.core.integration.overfastapi.dto.PlayerCareerStats;

/** Interactive state for a /top_heroes message. The page counter is safely published across Reactor threads. */
public class TopHeroesSession {

    private final String userId;
    private final String playerId;
    private final String mode;
    private final String statPath;
    private final PlayerCareerStats stats;

    private volatile int page;

    public TopHeroesSession(String userId, String playerId, String mode, String statPath, PlayerCareerStats stats) {
        this.userId = userId;
        this.playerId = playerId;
        this.mode = mode;
        this.statPath = statPath;
        this.stats = stats;
    }

    public String userId() {
        return userId;
    }

    public String playerId() {
        return playerId;
    }

    public String mode() {
        return mode;
    }

    public String statPath() {
        return statPath;
    }

    public PlayerCareerStats stats() {
        return stats;
    }

    public int page() {
        return page;
    }

    public void nextPage() {
        page++;
    }

    public void previousPage() {
        page--;
    }
}
