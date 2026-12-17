package io.github.lakshdarji.approvals.company;

import java.util.Optional;
import java.util.UUID;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

public interface AppUserRepository extends JpaRepository<AppUser, UUID> {
    @Query("select u from AppUser u join fetch u.company where lower(u.email) = lower(:email)")
    Optional<AppUser> findForSignIn(String email);
}
