package dev.agentpulse.security;

import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;

/** Writes the same JSON error shape the controllers produce, for errors raised inside the security filter chain. */
public final class JsonErrors {
    private JsonErrors() {}

    public static void write(HttpServletResponse res, HttpStatus status, String message) throws IOException {
        res.setStatus(status.value());
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        String safe = message.replace("\\", "\\\\").replace("\"", "\\\"");
        res.getWriter().write("{\"timestamp\":\"" + Instant.now() + "\",\"status\":" + status.value() + ",\"message\":\"" + safe + "\"}");
    }
}
