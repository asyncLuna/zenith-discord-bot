package dev.asyncluna.zenith.core.integration;

import dev.asyncluna.zenith.core.util.HttpUtils;
import java.io.IOException;
import java.net.URI;
import java.time.Duration;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.util.UriBuilder;
import reactor.core.publisher.Mono;
import reactor.util.retry.Retry;
import tools.jackson.core.JacksonException;

/**
 * Shared cache-aside GET client for the external JSON APIs. Cache reads happen at subscription time, concurrent
 * misses for the same key share a single in-flight request, and transient failures are retried before giving up.
 */
@Component
@Slf4j
public class CachedWebClient {

    private final ConcurrentHashMap<String, Mono<?>> inFlightRequests = new ConcurrentHashMap<>();

    public <T> Mono<T> get(
            String cacheScope,
            String cacheKey,
            Supplier<T> cacheGet,
            Consumer<T> cachePut,
            Function<UriBuilder, URI> uriFunction,
            Class<T> type) {
        String flightKey = cacheScope + ":" + cacheKey + ":" + type.getName();
        return Mono.defer(() -> {
            T cached = cacheGet.get();
            if (cached != null) {
                log.debug("Cache hit for scope={} key={}", cacheScope, cacheKey);
                return Mono.just(cached);
            }
            return fetchShared(flightKey, cachePut, uriFunction, type);
        });
    }

    @SuppressWarnings("unchecked")
    private <T> Mono<T> fetchShared(
            String flightKey, Consumer<T> cachePut, Function<UriBuilder, URI> uriFunction, Class<T> type) {
        Mono<T> flight = (Mono<T>) inFlightRequests.computeIfAbsent(
                flightKey,
                key -> fetch(cachePut, uriFunction, type).cache().doFinally(signal -> inFlightRequests.remove(key)));
        return flight;
    }

    private <T> Mono<T> fetch(Consumer<T> cachePut, Function<UriBuilder, URI> uriFunction, Class<T> type) {
        return HttpUtils.WEB_CLIENT
                .get()
                .uri(uriBuilder -> {
                    URI uri = uriFunction.apply(uriBuilder);
                    log.debug("Outbound GET {}", uri);
                    return uri;
                })
                .retrieve()
                .bodyToMono(String.class)
                .map(json -> parse(json, type))
                .retryWhen(Retry.backoff(2, Duration.ofMillis(200)).filter(this::isRetryable))
                .onErrorMap(Throwable.class, this::unwrapRetryExhausted)
                .doOnNext(cachePut);
    }

    private <T> T parse(String json, Class<T> type) {
        try {
            return HttpUtils.OBJECT_MAPPER.readValue(json, type);
        } catch (JacksonException exception) {
            throw new RuntimeException("Failed to parse JSON response", exception);
        }
    }

    // RetryExhaustedException is package-private in Reactor; unwrap it by type name so callers still
    // receive the underlying failure (e.g. WebClientResponseException for their error mapping).
    private Throwable unwrapRetryExhausted(Throwable error) {
        if (error.getClass().getSimpleName().equals("RetryExhaustedException") && error.getCause() != null) {
            return error.getCause();
        }
        return error;
    }

    private boolean isRetryable(Throwable error) {
        if (error instanceof WebClientResponseException webException) {
            int status = webException.getStatusCode().value();
            return status >= 500 || status == 429;
        }
        return error instanceof IOException;
    }
}
