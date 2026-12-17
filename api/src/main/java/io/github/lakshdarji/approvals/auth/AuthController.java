package io.github.lakshdarji.approvals.auth;

import io.github.lakshdarji.approvals.company.AppUser;
import io.github.lakshdarji.approvals.company.AppUserRepository;
import io.github.lakshdarji.approvals.company.Role;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.time.Instant;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.oauth2.jose.jws.MacAlgorithm;
import org.springframework.security.oauth2.jwt.*;
import org.springframework.web.ErrorResponseException;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {
    public record SignIn(@NotBlank String email, @NotBlank String password) {}
    public record Session(String token, Instant expiresAt, UUID userId, String name, Role role, String company) {}

    private final AppUserRepository users;
    private final PasswordEncoder passwords;
    private final JwtEncoder jwts;
    private final JwtProperties properties;
    private final String unknownUserHash;

    AuthController(AppUserRepository users, PasswordEncoder passwords, JwtEncoder jwts, JwtProperties properties) {
        this.users = users;
        this.passwords = passwords;
        this.jwts = jwts;
        this.properties = properties;
        this.unknownUserHash = passwords.encode(UUID.randomUUID().toString());
    }

    @PostMapping("/login")
    @SecurityRequirements
    Session signIn(@Valid @RequestBody SignIn form) {
        AppUser user = users.findForSignIn(form.email().strip()).orElse(null);
        // Always check a hash, so response time doesn't reveal which emails exist.
        boolean matches = passwords.matches(form.password(), user == null ? unknownUserHash : user.getPasswordHash());
        if (user == null || !matches) {
            throw new ErrorResponseException(HttpStatus.UNAUTHORIZED,
                    ProblemDetail.forStatusAndDetail(HttpStatus.UNAUTHORIZED, "Email or password is incorrect."), null);
        }
        Instant now = Instant.now(), expires = now.plus(properties.lifetime());
        var claims = JwtClaimsSet.builder().subject(user.getId().toString()).issuedAt(now).expiresAt(expires)
                .claim("company", user.getCompany().getId().toString())
                .claim("role", user.getRole().name()).build();
        var header = JwsHeader.with(MacAlgorithm.HS256).build();
        String token = jwts.encode(JwtEncoderParameters.from(header, claims)).getTokenValue();
        return new Session(token, expires, user.getId(), user.getFullName(), user.getRole(), user.getCompany().getName());
    }
}
