package io.github.lakshdarji.approvals.request;

import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/requests")
public class RequestController {
    public record Note(@Size(max = 500) String note) {}
    public record PageView(List<RequestView> items, int page, int pages, long total) {}

    private final RequestService service;

    RequestController(RequestService service) { this.service = service; }

    @GetMapping
    PageView list(@RequestParam(required = false) RequestStatus status,
                  @RequestParam(defaultValue = "false") boolean mine,
                  @RequestParam(defaultValue = "0") @Min(0) int page,
                  @RequestParam(defaultValue = "20") @Min(1) @Max(100) int size) {
        var found = service.list(status, mine, page, size);
        return new PageView(found.getContent(), page, found.getTotalPages(), found.getTotalElements());
    }

    @GetMapping("/{id}")
    RequestView get(@PathVariable UUID id) { return service.get(id); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    RequestView submit(@Valid @RequestBody NewRequest form) { return service.submit(form); }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('MANAGER')")
    RequestView approve(@PathVariable UUID id, @Valid @RequestBody Note body) { return service.decide(id, true, body.note()); }

    @PostMapping("/{id}/reject")
    @PreAuthorize("hasRole('MANAGER')")
    RequestView reject(@PathVariable UUID id, @Valid @RequestBody Note body) { return service.decide(id, false, body.note()); }

    @PostMapping("/{id}/cancel")
    RequestView cancel(@PathVariable UUID id) { return service.cancel(id); }
}
