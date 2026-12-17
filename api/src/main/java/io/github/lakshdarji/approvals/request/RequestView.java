package io.github.lakshdarji.approvals.request;

import io.github.lakshdarji.approvals.company.AppUser;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

public record RequestView(UUID id, RequestType type, String title, String details, LocalDate startDate, LocalDate endDate,
                          BigDecimal amount, RequestStatus status, Person requester, Person decidedBy, String decisionNote,
                          Instant createdAt, Instant decidedAt) {

    public record Person(UUID id, String name) {
        static Person of(AppUser user) { return user == null ? null : new Person(user.getId(), user.getFullName()); }
    }

    static RequestView of(ApprovalRequest r) {
        return new RequestView(r.getId(), r.getType(), r.getTitle(), r.getDetails(), r.getStartDate(), r.getEndDate(),
                r.getAmount(), r.getStatus(), Person.of(r.getRequester()), Person.of(r.getDecidedBy()), r.getDecisionNote(),
                r.getCreatedAt(), r.getDecidedAt());
    }
}
