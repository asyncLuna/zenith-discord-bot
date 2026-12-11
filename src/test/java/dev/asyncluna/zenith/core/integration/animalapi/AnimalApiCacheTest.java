package dev.asyncluna.zenith.core.integration.animalapi;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class AnimalApiCacheTest {

    @Test
    void entriesExpireAfterTtl() throws InterruptedException {
        AnimalApiCache cache = new AnimalApiCache();
        cache.put(AnimalApiEndpoint.GET_RANDOM_IMAGE, "image:cat", "value", 1);

        assertThat(cache.get(AnimalApiEndpoint.GET_RANDOM_IMAGE, "image:cat", String.class))
                .isEqualTo("value");
        assertThat(cache.get(AnimalApiEndpoint.GET_RANDOM_IMAGE, "image:cat", Integer.class))
                .isNull();

        long deadline = System.currentTimeMillis() + 5_000;
        while (System.currentTimeMillis() < deadline
                && cache.get(AnimalApiEndpoint.GET_RANDOM_IMAGE, "image:cat", String.class) != null) {
            Thread.sleep(100);
        }

        assertThat(cache.get(AnimalApiEndpoint.GET_RANDOM_IMAGE, "image:cat", String.class))
                .isNull();
    }
}
