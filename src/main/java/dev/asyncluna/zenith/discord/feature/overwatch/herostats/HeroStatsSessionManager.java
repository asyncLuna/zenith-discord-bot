package dev.asyncluna.zenith.discord.feature.overwatch.herostats;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class HeroStatsSessionManager {

    private final Cache<String, HeroStatsSession> sessions = Caffeine.newBuilder()
            .expireAfterWrite(15, TimeUnit.MINUTES)
            .maximumSize(10_000)
            .build();

    public void put(String sessionId, HeroStatsSession session) {
        sessions.put(sessionId, session);
    }

    public HeroStatsSession get(String sessionId) {
        return sessions.getIfPresent(sessionId);
    }
}
