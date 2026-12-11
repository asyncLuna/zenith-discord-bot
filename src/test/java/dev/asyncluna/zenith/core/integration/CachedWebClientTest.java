package dev.asyncluna.zenith.core.integration;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpServer;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.reactive.function.client.WebClientResponseException;
import org.springframework.web.util.UriBuilder;

class CachedWebClientTest {

    private HttpServer server;
    private ExecutorService executor;
    private final AtomicInteger hits = new AtomicInteger();
    private final AtomicInteger failuresBeforeSuccess = new AtomicInteger();

    private final CachedWebClient client = new CachedWebClient();
    private final AtomicReference<Payload> cached = new AtomicReference<>();

    record Payload(String value) {}

    @BeforeEach
    void startServer() throws Exception {
        hits.set(0);
        failuresBeforeSuccess.set(0);
        cached.set(null);
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        executor = Executors.newCachedThreadPool();
        server.setExecutor(executor);
        server.createContext("/test", exchange -> {
            int hit = hits.incrementAndGet();
            boolean fail = hit <= failuresBeforeSuccess.get();
            byte[] body = (fail ? "boom" : "{\"value\":\"ok\"}").getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            exchange.sendResponseHeaders(fail ? 500 : 200, body.length);
            try (OutputStream out = exchange.getResponseBody()) {
                out.write(body);
            }
        });
        server.start();
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
        executor.shutdownNow();
    }

    private Function<UriBuilder, URI> uri() {
        return builder -> URI.create("http://127.0.0.1:" + server.getAddress().getPort() + "/test");
    }

    private Payload fetch() {
        return client.get("test", "key", cached::get, cached::set, uri(), Payload.class)
                .block();
    }

    @Test
    void fetchesOnceThenServesFromCache() {
        assertThat(fetch().value()).isEqualTo("ok");
        assertThat(fetch().value()).isEqualTo("ok");

        assertThat(hits.get()).isEqualTo(1);
    }

    @Test
    void retriesTransientServerErrors() {
        failuresBeforeSuccess.set(1);

        assertThat(fetch().value()).isEqualTo("ok");
        assertThat(hits.get()).isEqualTo(2);
    }

    @Test
    void doesNotCacheErrors() {
        failuresBeforeSuccess.set(Integer.MAX_VALUE);

        assertThatThrownBy(this::fetch).isInstanceOf(WebClientResponseException.class);
        assertThat(cached.get()).isNull();
        int hitsAfterFirstFailure = hits.get();
        assertThat(hitsAfterFirstFailure).isGreaterThan(1);

        assertThatThrownBy(this::fetch).isInstanceOf(WebClientResponseException.class);
        assertThat(hits.get()).isGreaterThan(hitsAfterFirstFailure);
    }
}
