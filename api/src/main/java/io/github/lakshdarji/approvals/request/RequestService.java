package io.github.lakshdarji.approvals.request;

import io.github.lakshdarji.approvals.auth.CurrentUser;
import io.github.lakshdarji.approvals.company.AppUserRepository;
import io.github.lakshdarji.approvals.dashboard.RequestsChanged;
import java.util.List;
import java.util.UUID;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional
public class RequestService {
    private final ApprovalRequestRepository requests;
    private final AppUserRepository users;
    private final ApplicationEventPublisher events;

    RequestService(ApprovalRequestRepository requests, AppUserRepository users, ApplicationEventPublisher events) {
        this.requests = requests;
        this.users = users;
        this.events = events;
    }

    /** Employees only ever see their own requests. Managers see the company's, or their own with mine=true. */
    @Transactional(readOnly = true)
    public Page<RequestView> list(RequestStatus status, boolean mine, int page, int size) {
        var me = CurrentUser.require();
        var statuses = status == null ? List.of(RequestStatus.values()) : List.of(status);
        // The queue is worked oldest first; everything else reads newest first.
        var direction = status == RequestStatus.PENDING ? Sort.Direction.ASC : Sort.Direction.DESC;
        var paging = PageRequest.of(page, size, Sort.by(direction, "createdAt").and(Sort.by("id")));
        var found = mine || !me.isManager()
                ? requests.findByStatusInAndRequesterId(statuses, me.id(), paging)
                : requests.findByStatusIn(statuses, paging);
        return found.map(RequestView::of);
    }

    @Transactional(readOnly = true)
    public RequestView get(UUID id) { return RequestView.of(visible(id)); }

    public RequestView submit(NewRequest form) {
        var requester = users.getReferenceById(CurrentUser.require().id());
        var request = switch (form.type()) {
            case LEAVE -> {
                if (form.startDate() == null || form.endDate() == null) throw new RequestProblem.Invalid("Leave needs a first and last day.");
                if (form.endDate().isBefore(form.startDate())) throw new RequestProblem.Invalid("The last day can't be before the first day.");
                yield ApprovalRequest.leave(requester, form.title().strip(), form.details(), form.startDate(), form.endDate());
            }
            case EXPENSE -> {
                if (form.amount() == null) throw new RequestProblem.Invalid("An expense needs an amount.");
                yield ApprovalRequest.expense(requester, form.title().strip(), form.details(), form.amount());
            }
        };
        return changed(requests.save(request));
    }

    public RequestView decide(UUID id, boolean approve, String note) {
        var me = CurrentUser.require();
        var request = visible(id);
        if (request.belongsTo(me.id())) throw new RequestProblem.NotAllowed("You can't decide your own request. Ask another manager.");
        if (!approve && (note == null || note.isBlank())) throw new RequestProblem.Invalid("Say why, so the requester knows what to change.");
        request.decide(users.getReferenceById(me.id()), approve, note);
        return changed(request);
    }

    public RequestView cancel(UUID id) {
        var request = visible(id);
        if (!request.belongsTo(CurrentUser.require().id())) throw new RequestProblem.NotAllowed("Only the person who sent a request can cancel it.");
        request.cancel();
        return changed(request);
    }

    /** Not found, rather than forbidden, so ids from other people or companies reveal nothing. */
    private ApprovalRequest visible(UUID id) {
        var me = CurrentUser.require();
        return requests.findById(id).filter(r -> me.isManager() || r.belongsTo(me.id())).orElseThrow(RequestProblem.NotFound::new);
    }

    private RequestView changed(ApprovalRequest request) {
        events.publishEvent(new RequestsChanged(CurrentUser.require().companyId()));
        return RequestView.of(request);
    }
}
