package dev.agentpulse.security;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class JwtServiceTests {
    @Test void placeholderSecretIsRefusedOutsideLocalProfiles() {
        assertThatThrownBy(() -> JwtService.validateSecret(JwtService.PLACEHOLDER_SECRET, false))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("JWT_SECRET");
    }
    @Test void placeholderSecretIsAllowedLocally() {
        assertThatCode(() -> JwtService.validateSecret(JwtService.PLACEHOLDER_SECRET, true)).doesNotThrowAnyException();
    }
    @Test void shortSecretIsAlwaysRefused() {
        assertThatThrownBy(() -> JwtService.validateSecret("short", true)).isInstanceOf(IllegalStateException.class);
    }
    @Test void strongCustomSecretIsAcceptedInProd() {
        assertThatCode(() -> JwtService.validateSecret("a-real-random-secret-that-is-long-enough-1234", false)).doesNotThrowAnyException();
    }
}
