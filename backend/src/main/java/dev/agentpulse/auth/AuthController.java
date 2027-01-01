package dev.agentpulse.auth;

import dev.agentpulse.common.ApiException;
import dev.agentpulse.security.CurrentUser;
import dev.agentpulse.security.JwtService;
import dev.agentpulse.user.User;
import dev.agentpulse.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1")
public class AuthController {
    record RegisterRequest(@Email @NotBlank String email, @NotBlank @Size(min = 8, max = 72) String password, String displayName) {}
    record LoginRequest(@NotBlank String email, @NotBlank String password) {}
    record UserDto(UUID id, String email, String displayName) {}
    record AuthResponse(String accessToken, UserDto user) {}

    private final UserRepository users;
    private final PasswordEncoder encoder;
    private final JwtService jwt;

    public AuthController(UserRepository users, PasswordEncoder encoder, JwtService jwt) {
        this.users = users; this.encoder = encoder; this.jwt = jwt;
    }

    @PostMapping("/auth/register") @ResponseStatus(HttpStatus.CREATED)
    AuthResponse register(@Valid @RequestBody RegisterRequest r) {
        if (users.existsByEmailIgnoreCase(r.email())) throw ApiException.conflict("Email already registered");
        User u = new User();
        u.setEmail(r.email().toLowerCase()); u.setDisplayName(r.displayName());
        u.setPasswordHash(encoder.encode(r.password()));
        users.save(u);
        return response(u);
    }

    @PostMapping("/auth/login")
    AuthResponse login(@Valid @RequestBody LoginRequest r) {
        User u = users.findByEmailIgnoreCase(r.email())
                .filter(x -> encoder.matches(r.password(), x.getPasswordHash()))
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials"));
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
