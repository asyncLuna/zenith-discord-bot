package dev.asyncluna.zenith.core.integration.overfastapi;

import dev.asyncluna.zenith.core.integration.CachedWebClient;
import java.net.URI;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.web.util.UriBuilder;
import reactor.core.publisher.Mono;

@Component
@RequiredArgsConstructor
public class OverfastApiClient {

    private final OverfastApiCache cache;
    private final CachedWebClient cachedWebClient;

    public <T> Mono<T> get(
            OverfastApiEndpoint endpoint, String cacheKey, Function<UriBuilder, URI> uriFunction, Class<T> type) {
        return cachedWebClient.get(
                "overfast:" + endpoint.name(),
                cacheKey,
                () -> cache.get(endpoint, cacheKey, type),
                response -> cache.put(endpoint, cacheKey, response, endpoint.getTtlSeconds()),
                uriFunction,
                type);
    }
}
