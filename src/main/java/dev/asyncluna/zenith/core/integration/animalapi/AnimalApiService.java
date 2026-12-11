package dev.asyncluna.zenith.core.integration.animalapi;

import dev.asyncluna.zenith.core.integration.CachedWebClient;
import java.net.URI;
import java.util.function.Function;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.util.UriBuilder;
import org.springframework.web.util.UriComponentsBuilder;
import reactor.core.publisher.Mono;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnimalApiService {

    private final AnimalApiCache cache;
    private final CachedWebClient cachedWebClient;

    public Mono<String> getRandomAnimalImageUrl(AnimalApiType animalType) {
        log.debug("Fetching random animal image URL from Animality API for animalType={}", animalType);

        String cacheKey = "image:" + animalType.getApiName();
        Function<UriBuilder, URI> uriFunction =
                builder -> UriComponentsBuilder.fromUriString(AnimalApiEndpoint.BASE_URL)
                        .path(AnimalApiEndpoint.GET_RANDOM_IMAGE.getPath())
                        .buildAndExpand(animalType.getApiName())
                        .toUri();

        return getWithCache(AnimalApiEndpoint.GET_RANDOM_IMAGE, cacheKey, uriFunction, AnimalApiResponse.class)
                .map(AnimalApiResponse::image);
    }

    public Mono<String> getRandomAnimalFact(AnimalApiType animalType) {
        log.debug("Fetching random animal fact from Animality API for animalType={}", animalType);

        String cacheKey = "fact:" + animalType.getApiName();
        Function<UriBuilder, URI> uriFunction =
                builder -> UriComponentsBuilder.fromUriString(AnimalApiEndpoint.BASE_URL)
                        .path(AnimalApiEndpoint.GET_RANDOM_FACT.getPath())
                        .buildAndExpand(animalType.getApiName())
                        .toUri();

        return getWithCache(AnimalApiEndpoint.GET_RANDOM_FACT, cacheKey, uriFunction, AnimalApiResponse.class)
                .map(AnimalApiResponse::fact);
    }

    public Mono<AnimalApiResponse> getRandomAnimalImageAndFact(AnimalApiType animalType) {
        log.debug("Fetching random animal image and fact from Animality API for animalType={}", animalType);

        String cacheKey = "all:" + animalType.getApiName();
        Function<UriBuilder, URI> uriFunction =
                builder -> UriComponentsBuilder.fromUriString(AnimalApiEndpoint.BASE_URL)
                        .path(AnimalApiEndpoint.GET_IMAGE_AND_FACT.getPath())
                        .buildAndExpand(animalType.getApiName())
                        .toUri();

        return getWithCache(AnimalApiEndpoint.GET_IMAGE_AND_FACT, cacheKey, uriFunction, AnimalApiResponse.class);
    }

    private <T> Mono<T> getWithCache(
            AnimalApiEndpoint endpoint, String cacheKey, Function<UriBuilder, URI> uriFunction, Class<T> type) {
        return cachedWebClient.get(
                "animal:" + endpoint.name(),
                cacheKey,
                () -> cache.get(endpoint, cacheKey, type),
                response -> cache.put(endpoint, cacheKey, response, endpoint.getTtlSeconds()),
                uriFunction,
                type);
    }
}
