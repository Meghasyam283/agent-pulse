package dev.agentpulse.security;

import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

public final class CurrentUser {
    private CurrentUser() {}
    public static UUID id() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return UUID.fromString(a.getName());
    }
}
