package dev.agentpulse.security;

import dev.agentpulse.project.ApiKey;
import dev.agentpulse.project.ApiKeyRepository;
import dev.agentpulse.project.ProjectService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/** Authenticates SDK / ingestion calls via "Authorization: Bearer ap_..." or "X-API-Key". Principal = project id. */
public class ApiKeyAuthFilter extends OncePerRequestFilter {
    /** Reject oversized ingestion bodies before they are parsed (declared length; span count is capped separately). */
    static final long MAX_BODY_BYTES = 2L * 1024 * 1024;

    private final ApiKeyRepository keys;

    public ApiKeyAuthFilter(ApiKeyRepository keys) { this.keys = keys; }

    @Override
    protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
            throws ServletException, IOException {
        String raw = req.getHeader("X-API-Key");
        String auth = req.getHeader("Authorization");
        if (raw == null && auth != null && auth.startsWith("Bearer ")) raw = auth.substring(7);
        if (raw == null || !raw.startsWith("ap_")) {
            JsonErrors.write(res, HttpStatus.UNAUTHORIZED, "API key required"); return;
        }
        ApiKey key = keys.findByKeyHash(ProjectService.hash(raw)).filter(ApiKey::isUsable).orElse(null);
        if (key == null) {
            JsonErrors.write(res, HttpStatus.UNAUTHORIZED, "Invalid, revoked or expired API key"); return;
        }
        if (req.getContentLengthLong() > MAX_BODY_BYTES) {
            JsonErrors.write(res, HttpStatus.PAYLOAD_TOO_LARGE, "Request body exceeds 2 MB"); return;
        }
        SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken(
                key.getProjectId().toString(), null, List.of(new SimpleGrantedAuthority("ROLE_INGEST"))));
        chain.doFilter(req, res);
    }
}
