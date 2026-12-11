package dev.asyncluna.zenith.discord.feature.overwatch.herodata;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class HeroDataSessionManager {

    private final Cache<String, HeroDataSession> sessions = Caffeine.newBuilder()
            .expireAfterWrite(15, TimeUnit.MINUTES)
            .maximumSize(1000)
            .build();

    public void put(String sessionId, HeroDataSession session) {
        sessions.put(sessionId, session);
    }

    public HeroDataSession get(String sessionId) {
        return sessions.getIfPresent(sessionId);
    }
}
