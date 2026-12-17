package io.github.lakshdarji.approvals.request;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

/** No company filter appears here on purpose: Hibernate adds it. See CompanyIsolation. */
public interface ApprovalRequestRepository extends JpaRepository<ApprovalRequest, UUID> {

    @EntityGraph(attributePaths = {"requester", "decidedBy"})
    Page<ApprovalRequest> findByStatusIn(List<RequestStatus> statuses, Pageable page);

    @EntityGraph(attributePaths = {"requester", "decidedBy"})
    Page<ApprovalRequest> findByStatusInAndRequesterId(List<RequestStatus> statuses, UUID requesterId, Pageable page);

    interface StatusTotal {
        RequestStatus getStatus();
        long getTotal();
    }

    @Query("select r.status as status, count(r) as total from ApprovalRequest r group by r.status")
    List<StatusTotal> countByStatus();

    @Query("""
            select coalesce(sum(r.amount), 0) from ApprovalRequest r
            where r.status = RequestStatus.APPROVED and r.type = RequestType.EXPENSE""")
    BigDecimal approvedExpenses();

    @Query("""
            select avg(extract(epoch from r.decidedAt) - extract(epoch from r.createdAt)) from ApprovalRequest r
            where r.decidedAt is not null""")
    Double averageSecondsToDecide();
}
