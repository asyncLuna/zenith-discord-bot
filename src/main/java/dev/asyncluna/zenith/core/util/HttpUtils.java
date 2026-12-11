package dev.asyncluna.zenith.core.util;

import io.netty.channel.ChannelOption;
import java.time.Duration;
import lombok.NoArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.reactive.ReactorClientHttpConnector;
import org.springframework.web.reactive.function.client.WebClient;
import reactor.netty.http.client.HttpClient;
import tools.jackson.databind.ObjectMapper;

@NoArgsConstructor(access = lombok.AccessLevel.PRIVATE)
public final class HttpUtils {

    public static final String USER_AGENT = "zenith-discord-bot [github:asyncLuna]";

    private static final int MAX_IN_MEMORY_SIZE = 2 * 1024 * 1024;

    public static final WebClient WEB_CLIENT = WebClient.builder()
            .clientConnector(new ReactorClientHttpConnector(HttpClient.create()
                    .option(ChannelOption.CONNECT_TIMEOUT_MILLIS, 5_000)
                    .responseTimeout(Duration.ofSeconds(10))))
            .codecs(configurer -> configurer.defaultCodecs().maxInMemorySize(MAX_IN_MEMORY_SIZE))
            .defaultHeader(HttpHeaders.USER_AGENT, USER_AGENT)
            .defaultHeader(HttpHeaders.ACCEPT, MediaType.APPLICATION_JSON_VALUE)
            .build();

    public static final ObjectMapper OBJECT_MAPPER = new ObjectMapper();
}
