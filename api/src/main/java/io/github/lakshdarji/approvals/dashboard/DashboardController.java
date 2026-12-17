package io.github.lakshdarji.approvals.dashboard;

import io.github.lakshdarji.approvals.auth.CurrentUser;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class DashboardController {
    private final DashboardService service;

    DashboardController(DashboardService service) { this.service = service; }

    @GetMapping("/api/dashboard")
    @PreAuthorize("hasRole('MANAGER')")
    Dashboard get() { return service.forCompany(CurrentUser.require().companyId()); }
}
