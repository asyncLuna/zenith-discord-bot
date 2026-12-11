package dev.asyncluna.zenith.discord.client;

import static org.assertj.core.api.Assertions.assertThatCode;

import discord4j.common.retry.ReconnectOptions;
import org.junit.jupiter.api.Test;

/**
 * Regression guard: Discord4J 3.3.4's gateway bootstrap uses the legacy reactor-extra retry classes
 * (reactor.retry.Backoff/Jitter), which reactor-extra 3.7.0 removed. The build pins reactor-extra
 * 3.6.0 (see build.gradle.kts); this fails fast if a future dependency bump drops them again.
 */
class Discord4JReactorCompatibilityTest {

    @Test
    void legacyReactorRetryClassesUsedByDiscord4JArePresent() {
        assertThatCode(() -> {
                    Class.forName("reactor.retry.Backoff");
                    Class.forName("reactor.retry.Jitter");
                    ReconnectOptions.builder().build();
                })
                .doesNotThrowAnyException();
    }
}
