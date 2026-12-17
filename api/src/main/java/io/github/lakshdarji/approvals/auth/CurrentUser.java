package io.github.lakshdarji.approvals.auth;

import io.github.lakshdarji.approvals.company.Role;
import java.util.Optional;
import java.util.UUID;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;

/** Who is calling, read from the verified token. Nothing here comes from the request body or URL. */
public record CurrentUser(UUID id, UUID companyId, Role role) {

    public static Optional<CurrentUser> find() {
        var auth = SecurityContextHolder.getContext().getAuthentication();
        return auth != null && auth.getPrincipal() instanceof Jwt jwt ? Optional.of(from(jwt)) : Optional.empty();
    }

    public static CurrentUser require() {
        return find().orElseThrow(() -> new IllegalStateException("No signed-in user"));
    }

    private static CurrentUser from(Jwt jwt) {
        return new CurrentUser(UUID.fromString(jwt.getSubject()),
                UUID.fromString(jwt.getClaimAsString("company")),
                Role.valueOf(jwt.getClaimAsString("role")));
    }

    public boolean isManager() { return role == Role.MANAGER; }
}
