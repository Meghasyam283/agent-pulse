package dev.agentpulse.auth;

import dev.agentpulse.common.ApiException;
import dev.agentpulse.security.CurrentUser;
import dev.agentpulse.security.JwtService;
import dev.agentpulse.user.User;
import dev.agentpulse.user.UserRepository;
import jakarta.annotation.PostConstruct;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    record RegisterRequest(@Email @NotBlank @Size(max = 254) String email,
                           @NotBlank @Size(min = 8, max = 72) String password,
                           @Size(max = 120) String displayName) {}
    record LoginRequest(@NotBlank String email, @NotBlank String password) {}
    record UserDto(UUID id, String email, String displayName) {}
    record AuthResponse(String accessToken, UserDto user) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;
    /** Compared against when the email is unknown, so login time does not reveal which emails exist. */
    private String dummyHash;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users; this.encoder = encoder; this.jwt = jwt;
    }

    @PostConstruct
    void init() { dummyHash = encoder.encode("not-a-real-password"); }

    @PostMapping("/auth/register") @ResponseStatus(HttpStatus.CREATED)
    AuthResponse register(@Valid @RequestBody RegisterRequest r) {
        // bcrypt only uses the first 72 BYTES; reject longer input instead of silently truncating it
        if (r.password().getBytes(StandardCharsets.UTF_8).length > 72) throw ApiException.badRequest("password must be at most 72 bytes");
        String email = r.email().trim().toLowerCase();
        if (users.existsByEmailIgnoreCase(email)) throw ApiException.conflict("Email already registered");
        User u = new User();
        u.setEmail(email); u.setDisplayName(r.displayName());
        u.setPasswordHash(encoder.encode(r.password()));
        users.save(u);
        return response(u);
    }

    @PostMapping("/auth/login")
    AuthResponse login(@Valid @RequestBody LoginRequest r) {
        User u = users.findByEmailIgnoreCase(r.email().trim()).orElse(null);
        boolean ok = encoder.matches(r.password(), u != null ? u.getPasswordHash() : dummyHash);
        if (u == null || !ok) throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials");
        return response(u);
    }

    @GetMapping("/users/me")
    UserDto me() {
        User u = users.findById(CurrentUser.id()).orElseThrow(() -> ApiException.notFound("User"));
        return new UserDto(u.getId(), u.getEmail(), u.getDisplayName());
    }

    private AuthResponse response(User u) {
        return new AuthResponse(jwt.issue(u.getId(), u.getEmail()), new UserDto(u.getId(), u.getEmail(), u.getDisplayName()));
    }
}
