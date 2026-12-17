package io.github.lakshdarji.approvals.dashboard;

import io.github.lakshdarji.approvals.request.ApprovalRequestRepository;
import io.github.lakshdarji.approvals.request.RequestStatus;
import java.util.EnumMap;
import java.util.UUID;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.event.TransactionalEventListener;

@Service
public class DashboardService {
    public static final String CACHE = "dashboard";
    private final ApprovalRequestRepository requests;

    DashboardService(ApprovalRequestRepository requests) { this.requests = requests; }

    /** The totals scan every request in the company, so they are kept in Redis until something changes. */
    @Cacheable(cacheNames = CACHE, key = "#companyId")
    @Transactional(readOnly = true)
    public Dashboard forCompany(UUID companyId) {
        var totals = new EnumMap<RequestStatus, Long>(RequestStatus.class);
        requests.countByStatus().forEach(t -> totals.put(t.getStatus(), t.getTotal()));
        Double seconds = requests.averageSecondsToDecide();
        return new Dashboard(totals.getOrDefault(RequestStatus.PENDING, 0L), totals.getOrDefault(RequestStatus.APPROVED, 0L),
                totals.getOrDefault(RequestStatus.REJECTED, 0L), totals.getOrDefault(RequestStatus.CANCELLED, 0L),
                requests.approvedExpenses(), seconds == null ? null : Math.round(seconds / 360) / 10.0);
    }

    /**
     * Runs after the commit. Clearing it earlier would let another request cache the old totals again.
     * beforeInvocation makes Spring wait for Redis to confirm; otherwise the clearing may finish after the response is sent.
     */
    @TransactionalEventListener
    @CacheEvict(cacheNames = CACHE, key = "#event.companyId()", beforeInvocation = true)
    public void clear(RequestsChanged event) {}
}
