package dev.agentpulse.trace;

import java.util.*;
import java.util.regex.Pattern;

/** Scrubs secrets / PII from trace payloads before they are stored or shown to an LLM judge. */
public final class Redactor {
    private Redactor() {}

    private static final Set<String> SENSITIVE_KEYS = Set.of("password", "passwd", "secret", "token", "api_key", "apikey", "authorization", "card_number", "cvv", "ssn");
    private static final List<Pattern> PATTERNS = List.of(
            Pattern.compile("sk-[A-Za-z0-9_\\-]{16,}"),
            Pattern.compile("ap_[a-f0-9]{32,}"),
            Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._\\-]{16,}"),
            Pattern.compile("\\b(?:\\d[ -]?){13,16}\\b"));
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");
    public static final String MASK = "[REDACTED]";

    @SuppressWarnings("unchecked")
    public static Object redact(Object v) {
        if (v instanceof String s) return redactString(s);
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            ((Map<String, Object>) m).forEach((k, val) ->
                    out.put(k, SENSITIVE_KEYS.contains(k.toLowerCase()) ? MASK : redact(val)));
            return out;
        }
        if (v instanceof List<?> l) return l.stream().map(Redactor::redact).toList();
        return v;
    }

    public static String redactString(String s) {
        String r = s;
        for (Pattern p : PATTERNS) r = p.matcher(r).replaceAll(MASK);
        return EMAIL.matcher(r).replaceAll("[EMAIL]");
    }
}
