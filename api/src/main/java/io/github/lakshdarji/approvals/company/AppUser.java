package io.github.lakshdarji.approvals.company;

import jakarta.persistence.*;
import java.util.UUID;

/** Not filtered by company, because sign-in has to find a user before the company is known. */
@Entity
public class AppUser {
    @Id
    private UUID id;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private Company company;
    private String email;
    private String fullName;
    private String passwordHash;
    @Enumerated(EnumType.STRING)
    private Role role;

    protected AppUser() {}

    public UUID getId() { return id; }
    public Company getCompany() { return company; }
    public String getEmail() { return email; }
    public String getFullName() { return fullName; }
    public String getPasswordHash() { return passwordHash; }
    public Role getRole() { return role; }
}
