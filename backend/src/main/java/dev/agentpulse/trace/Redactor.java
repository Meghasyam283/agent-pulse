package dev.agentpulse.trace;

import java.util.*;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Scrubs secrets / PII from trace payloads before they are stored or shown to an LLM judge. */
public final class Redactor {
    private Redactor() {}

    public static final String MASK = "[REDACTED]";
    public static final String EMAIL_MASK = "[EMAIL]";
    private static final int MAX_DEPTH = 20;

    /** Compared after lower-casing and stripping "_", "-" and spaces, so api_key / apiKey / API-Key all match. */
    private static final List<String> SENSITIVE_KEY_SUFFIXES = List.of(
            "password", "passwd", "secret", "token", "apikey", "authorization", "cardnumber", "cvv", "ssn");

    private static final List<Pattern> SECRET_PATTERNS = List.of(
            Pattern.compile("sk-[A-Za-z0-9_\\-]{16,}"),
            Pattern.compile("ap_[a-f0-9]{32,}"),
            Pattern.compile("(?i)bearer\\s+[A-Za-z0-9._\\-]{16,}"));
    private static final Pattern EMAIL = Pattern.compile("[A-Za-z0-9._%+\\-]+@[A-Za-z0-9.\\-]+\\.[A-Za-z]{2,}");
    private static final Pattern CARD_CANDIDATE = Pattern.compile("\\b\\d(?:[ -]?\\d){12,18}\\b");

    public static Object redact(Object v) { return redact(v, 0); }

    private static Object redact(Object v, int depth) {
        if (v == null) return null;
        if (depth > MAX_DEPTH) return "[TRUNCATED]";
        if (v instanceof String s) return redactString(s);
        if (v instanceof Map<?, ?> m) {
            Map<String, Object> out = new LinkedHashMap<>();
            m.forEach((k, val) -> {
                String key = String.valueOf(k);
                out.put(key, isSensitiveKey(key) ? MASK : redact(val, depth + 1));
            });
            return out;
        }
        if (v instanceof Collection<?> c) return c.stream().map(x -> redact(x, depth + 1)).toList();
        return v;
    }

    static boolean isSensitiveKey(String key) {
        String k = key.toLowerCase().replaceAll("[_\\-\\s]", "");
        return SENSITIVE_KEY_SUFFIXES.stream().anyMatch(k::endsWith);   // endsWith: "accessToken" yes, "inputTokens" no
    }

    public static String redactString(String s) {
        if (s == null) return null;
        String r = s;
        for (Pattern p : SECRET_PATTERNS) r = p.matcher(r).replaceAll(MASK);
        r = redactCards(r);
        return EMAIL.matcher(r).replaceAll(EMAIL_MASK);
    }

    /** Only masks digit runs that pass the Luhn check, so timestamps and order numbers survive. */
    private static String redactCards(String s) {
        Matcher m = CARD_CANDIDATE.matcher(s);
        StringBuilder sb = new StringBuilder();
        while (m.find()) {
            String digits = m.group().replaceAll("[ -]", "");
            m.appendReplacement(sb, Matcher.quoteReplacement(digits.length() >= 13 && luhn(digits) ? MASK : m.group()));
        }
        m.appendTail(sb);
        return sb.toString();
    }

    static boolean luhn(String digits) {
        int sum = 0; boolean dbl = false;
        for (int i = digits.length() - 1; i >= 0; i--) {
            int d = digits.charAt(i) - '0';
            if (dbl && (d *= 2) > 9) d -= 9;
            sum += d; dbl = !dbl;
        }
        return sum % 10 == 0;
    }
}
