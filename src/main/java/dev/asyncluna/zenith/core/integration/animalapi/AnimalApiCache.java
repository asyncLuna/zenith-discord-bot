package dev.asyncluna.zenith.core.integration.animalapi;

import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.TimeUnit;
import org.springframework.stereotype.Component;

@Component
public class AnimalApiCache {

    private static final long MAX_ENTRIES_PER_ENDPOINT = 100;

    private final Map<AnimalApiEndpoint, Cache<String, Object>> caches = new ConcurrentHashMap<>();

    public <T> void put(AnimalApiEndpoint endpoint, String key, T value, long ttlSeconds) {
        caches.computeIfAbsent(
                        endpoint,
                        __ -> Caffeine.newBuilder()
                                .expireAfterWrite(ttlSeconds, TimeUnit.SECONDS)
                                .maximumSize(MAX_ENTRIES_PER_ENDPOINT)
                                .build())
                .put(key, value);
    }

    @SuppressWarnings("unchecked")
    public <T> T get(AnimalApiEndpoint endpoint, String key, Class<T> classType) {
        Cache<String, Object> cache = caches.get(endpoint);
        if (cache == null) return null;
        Object value = cache.getIfPresent(key);
        return classType.isInstance(value) ? (T) value : null;
    }
}
