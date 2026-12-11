package dev.asyncluna.zenith.discord.feature.overwatch.maps;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class MapSessionManager {

    private final Cache<String, MapSession> sessions = Caffeine.newBuilder()
            .expireAfterWrite(15, TimeUnit.MINUTES)
            .maximumSize(1000)
            .build();

    public void put(String sessionId, MapSession session) {
        sessions.put(sessionId, session);
    }

    public MapSession get(String sessionId) {
        return sessions.getIfPresent(sessionId);
    }
}
