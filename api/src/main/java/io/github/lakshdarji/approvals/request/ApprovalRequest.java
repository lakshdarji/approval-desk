package io.github.lakshdarji.approvals.request;

import io.github.lakshdarji.approvals.company.AppUser;
import jakarta.persistence.*;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;
import org.hibernate.annotations.TenantId;

@Entity
public class ApprovalRequest {
    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;
    @TenantId
    private UUID companyId;
    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    private AppUser requester;
    @Enumerated(EnumType.STRING)
    private RequestType type;
    private String title;
    private String details;
    private LocalDate startDate;
    private LocalDate endDate;
    private BigDecimal amount;
    @Enumerated(EnumType.STRING)
    private RequestStatus status = RequestStatus.PENDING;
    @ManyToOne(fetch = FetchType.LAZY)
    private AppUser decidedBy;
    private String decisionNote;
    private Instant createdAt = Instant.now();
    private Instant decidedAt;
    /** Two managers deciding at the same moment: the second one gets a conflict, not a silent overwrite. */
    @Version
    private long version;

    protected ApprovalRequest() {}

    private ApprovalRequest(AppUser requester, RequestType type, String title, String details) {
        this.requester = requester;
        this.type = type;
        this.title = title;
        this.details = details;
    }

    static ApprovalRequest leave(AppUser requester, String title, String details, LocalDate start, LocalDate end) {
        var request = new ApprovalRequest(requester, RequestType.LEAVE, title, details);
        request.startDate = start;
        request.endDate = end;
        return request;
    }

    static ApprovalRequest expense(AppUser requester, String title, String details, BigDecimal amount) {
        var request = new ApprovalRequest(requester, RequestType.EXPENSE, title, details);
        request.amount = amount;
        return request;
    }

    void decide(AppUser manager, boolean approve, String note) {
        requirePending();
        status = approve ? RequestStatus.APPROVED : RequestStatus.REJECTED;
        decidedBy = manager;
        decisionNote = note;
        decidedAt = Instant.now();
    }

    void cancel() {
        requirePending();
        status = RequestStatus.CANCELLED;
    }

    private void requirePending() {
        if (status != RequestStatus.PENDING) {
            throw new RequestProblem.Conflict("This request is already " + status.name().toLowerCase() + ".");
        }
    }

    boolean belongsTo(UUID userId) { return requester.getId().equals(userId); }

    public UUID getId() { return id; }
    public AppUser getRequester() { return requester; }
    public RequestType getType() { return type; }
    public String getTitle() { return title; }
    public String getDetails() { return details; }
    public LocalDate getStartDate() { return startDate; }
    public LocalDate getEndDate() { return endDate; }
    public BigDecimal getAmount() { return amount; }
    public RequestStatus getStatus() { return status; }
    public AppUser getDecidedBy() { return decidedBy; }
    public String getDecisionNote() { return decisionNote; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getDecidedAt() { return decidedAt; }
}
