package dev.agentpulse.trace;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.*;
import org.junit.jupiter.api.Test;

class RedactorTests {
    @SuppressWarnings("unchecked")
    private Map<String, Object> map(Object o) { return (Map<String, Object>) o; }

    @Test void masksSensitiveKeysInAnyStyle() {
        Map<String, Object> in = new LinkedHashMap<>();
        in.put("password", "x"); in.put("access_token", "x"); in.put("refreshToken", "x");
        in.put("API-Key", "x"); in.put("clientSecret", "x"); in.put("Authorization", "x"); in.put("cvv", "123");
        Map<String, Object> out = map(Redactor.redact(in));
        out.values().forEach(v -> assertThat(v).isEqualTo(Redactor.MASK));
    }

    @Test void keepsHarmlessKeys_evenWhenTheyContainToken() {
        Map<String, Object> out = map(Redactor.redact(Map.of("inputTokens", 300, "tokens", 5, "orderId", "A1001")));
        assertThat(out).containsEntry("inputTokens", 300).containsEntry("tokens", 5).containsEntry("orderId", "A1001");
    }

    @Test void masksSecretsAndEmailsInsideText() {
        String s = Redactor.redactString("key sk-abcdefghijklmnopqrstuv, Bearer abcdefghijklmnop1234, mail jane.doe@example.com");
        assertThat(s).doesNotContain("sk-abc").doesNotContain("abcdefghijklmnop1234").doesNotContain("jane.doe")
                .contains(Redactor.MASK).contains(Redactor.EMAIL_MASK);
    }

    @Test void masksRealCardNumbers_butNotTimestampsOrOrderNumbers() {
        assertThat(Redactor.redactString("card 4111 1111 1111 1111 ok")).contains(Redactor.MASK).doesNotContain("4111");
        assertThat(Redactor.redactString("card 4111-1111-1111-1111")).contains(Redactor.MASK);
        assertThat(Redactor.redactString("ts 1767225600000 order 1234567890123")).doesNotContain(Redactor.MASK);
    }

    @Test void walksNestedStructures() {
        Object out = Redactor.redact(Map.of("a", List.of(Map.of("token", "t", "mail", "a@b.io"))));
        assertThat(out.toString()).contains(Redactor.MASK).contains(Redactor.EMAIL_MASK).doesNotContain("a@b.io");
    }

    @Test void truncatesPathologicallyDeepInput_insteadOfOverflowingTheStack() {
        Object deep = "leaf";
        for (int i = 0; i < 200; i++) deep = Map.of("k", deep);
        assertThat(Redactor.redact(deep).toString()).contains("[TRUNCATED]");
    }

    @Test void nullAndPrimitivesPassThrough() {
        assertThat(Redactor.redact(null)).isNull();
        assertThat(Redactor.redact(42)).isEqualTo(42);
        assertThat(Redactor.redactString(null)).isNull();
    }

    @Test void luhn() {
        assertThat(Redactor.luhn("4111111111111111")).isTrue();
        assertThat(Redactor.luhn("4111111111111112")).isFalse();
    }
}
