package AskRepo.backend.services.github;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

class GithubApiClientTests {
    private static final int THREADS = 4;
    private static final int CALLS = 2_000;

    @Test
    void concurrentCallsKeepTheirOwnToken() throws Exception {
        ThreadLocal<String> expected = new ThreadLocal<>();
        AtomicInteger requests = new AtomicInteger();
        AtomicInteger wrongToken = new AtomicInteger();
        var builder = RestClient.builder().requestInterceptor((request, body, execution) -> {
            requests.incrementAndGet();
            if (!("Bearer " + expected.get()).equals(
                    request.getHeaders().getFirst(HttpHeaders.AUTHORIZATION))) {
                wrongToken.incrementAndGet();
            }
            throw new IOException("no network in tests");
        });
        var client = new GithubApiClient(builder);

        var pool = Executors.newFixedThreadPool(THREADS);
        for (int t = 0; t < THREADS; t++) {
            String token = "token-" + t;
            pool.submit(() -> {
                expected.set(token);
                for (int i = 0; i < CALLS; i++) {
                    try {
                        client.listUserRepos(token);
                    } catch (ResourceAccessException ignored) {
                        // thrown by the interceptor above
                    }
                }
            });
        }
        pool.shutdown();

        assertThat(pool.awaitTermination(30, TimeUnit.SECONDS)).isTrue();
        assertThat(requests).hasValue(THREADS * CALLS);
        assertThat(wrongToken).hasValue(0);
    }
}
