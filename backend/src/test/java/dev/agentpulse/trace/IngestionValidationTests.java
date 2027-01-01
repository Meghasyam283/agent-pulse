package dev.agentpulse.trace;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import com.jayway.jsonpath.JsonPath;
import dev.agentpulse.ApiTestSupport;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;

class IngestionValidationTests extends ApiTestSupport {

    @Test void rejectsInvalidStatusTypeAndNegativeNumbers() throws Exception {
        Setup s = setup();
        String a = s.agentId();
        ingest(s, "{\"agentId\":\"" + a + "\",\"traceId\":\"v1\",\"status\":\"WEIRD\"}").andExpect(status().isBadRequest());
        ingest(s, "{\"agentId\":\"" + a + "\",\"traceId\":\"v2\",\"spans\":[{\"type\":\"banana\",\"name\":\"x\"}]}").andExpect(status().isBadRequest());
        ingest(s, "{\"agentId\":\"" + a + "\",\"traceId\":\"v3\",\"durationMs\":-5}").andExpect(status().isBadRequest());
        ingest(s, "{\"agentId\":\"" + a + "\",\"traceId\":\"v4\",\"inputTokens\":-1}").andExpect(status().isBadRequest());
        ingest(s, "{\"agentId\":\"" + a + "\"}").andExpect(status().isBadRequest());                       // traceId missing
        ingest(s, "{not json").andExpect(status().isBadRequest()).andExpect(jsonPath("$.message").exists());
    }

    @Test void capsTheNumberOfSpans() throws Exception {
        Setup s = setup();
        String span = "{\"type\":\"llm\",\"name\":\"x\"}";
        String spans = String.join(",", Collections.nCopies(TraceService.MAX_SPANS + 1, span));
        ingest(s, "{\"agentId\":\"" + s.agentId() + "\",\"traceId\":\"big\",\"spans\":[" + spans + "]}").andExpect(status().isBadRequest());
        String ok = String.join(",", Collections.nCopies(TraceService.MAX_SPANS, span));
        ingest(s, "{\"agentId\":\"" + s.agentId() + "\",\"traceId\":\"max\",\"spans\":[" + ok + "]}").andExpect(status().isCreated());
    }

    @Test void rejectsOversizedBodies() throws Exception {
        Setup s = setup();
        String pad = "x".repeat(2 * 1024 * 1024 + 10);
        ingest(s, "{\"agentId\":\"" + s.agentId() + "\",\"traceId\":\"huge\",\"input\":\"" + pad + "\"}").andExpect(status().isPayloadTooLarge());
    }

    @Test void secretsInSpansAndErrorsAreRedacted_andTokensSurvive() throws Exception {
        Setup s = setup();
        String body = "{\"agentId\":\"" + s.agentId() + "\",\"traceId\":\"red\",\"inputTokens\":7,"
                + "\"spans\":[{\"type\":\"tool\",\"name\":\"call\",\"status\":\"error\",\"error\":\"401 for Bearer abcdefghijklmnop1234 user a@b.io\","
                + "\"input\":{\"access_token\":\"zzz\",\"card\":\"4111 1111 1111 1111\",\"inputTokens\":9}}]}";
        String res = ingest(s, body).andExpect(status().isCreated()).andExpect(jsonPath("$.inputTokens").value(7)).andReturn().getResponse().getContentAsString();
        String id = JsonPath.read(res, "$.id");
        String detail = authGet("/api/v1/traces/" + id, s.token()).andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
        assertThat(detail).doesNotContain("abcdefghijklmnop1234").doesNotContain("a@b.io").doesNotContain("zzz").doesNotContain("4111");
        assertThat((Integer) JsonPath.read(detail, "$.spans[0].input.inputTokens")).isEqualTo(9);
        assertThat((String) JsonPath.read(detail, "$.spans[0].status")).isEqualTo("ERROR");
    }

    @Test void concurrentRetriesOfTheSameTraceCreateExactlyOneRow() throws Exception {
        Setup s = setup();
        int threads = 8;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch go = new CountDownLatch(1);
        AtomicInteger created = new AtomicInteger(), ok = new AtomicInteger(), failed = new AtomicInteger();
        List<Future<?>> fs = new ArrayList<>();
        for (int i = 0; i < threads; i++) fs.add(pool.submit(() -> {
            try {
                go.await();
                int code = ingest(s, trace(s, "race")).andReturn().getResponse().getStatus();
                if (code == 201) created.incrementAndGet(); else if (code == 200) ok.incrementAndGet(); else failed.incrementAndGet();
            } catch (Exception e) { failed.incrementAndGet(); }
            return null;
        }));
        go.countDown();
        for (Future<?> f : fs) f.get(60, TimeUnit.SECONDS);
        pool.shutdown();

        assertThat(failed.get()).as("no request may fail").isZero();
        assertThat(created.get()).as("exactly one creator").isEqualTo(1);
        assertThat(ok.get()).isEqualTo(threads - 1);
        authGet("/api/v1/traces?agentId=" + s.agentId(), s.token()).andExpect(jsonPath("$.length()").value(1));
    }

    @Test void listFiltersAndPaginates_andRejectsBadStatus() throws Exception {
        Setup s = setup();
        for (int i = 0; i < 3; i++) ingest(s, "{\"agentId\":\"" + s.agentId() + "\",\"traceId\":\"p" + i + "\",\"status\":\"" + (i == 0 ? "error" : "success") + "\"}").andExpect(status().isCreated());
        authGet("/api/v1/traces?status=error", s.token()).andExpect(jsonPath("$.length()").value(1));
        authGet("/api/v1/traces?size=2", s.token()).andExpect(jsonPath("$.length()").value(2));
        authGet("/api/v1/traces?size=2&page=1", s.token()).andExpect(jsonPath("$.length()").value(1));
        authGet("/api/v1/traces?status=bogus", s.token()).andExpect(status().isBadRequest());
        authGet("/api/v1/traces/not-a-uuid", s.token()).andExpect(status().isBadRequest());
        authGet("/api/v1/traces/" + UUID.randomUUID(), s.token()).andExpect(status().isNotFound());
    }
}
