package dev.asyncluna.zenith.discord.client;

import discord4j.core.GatewayDiscordClient;
import jakarta.annotation.PreDestroy;
import java.time.Duration;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.annotation.Profile;
import org.springframework.stereotype.Component;

/** Disconnects the gateway cleanly when the application context closes. */
@Component
@Profile("!test")
@RequiredArgsConstructor
@Slf4j
public class DiscordClientShutdownListener {

    private final GatewayDiscordClient gatewayDiscordClient;

    @PreDestroy
    public void disconnect() {
        log.info("Disconnecting Discord gateway");
        gatewayDiscordClient
                .logout()
                .timeout(Duration.ofSeconds(10))
                .doOnError(error -> log.warn("Discord gateway disconnect did not complete cleanly", error))
                .subscribe();
    }
}
