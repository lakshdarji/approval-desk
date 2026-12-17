package io.github.lakshdarji.approvals.company;

import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import java.util.UUID;

@Entity
public class Company {
    @Id
    private UUID id;
    private String name;

    protected Company() {}

    public UUID getId() { return id; }
    public String getName() { return name; }
}
