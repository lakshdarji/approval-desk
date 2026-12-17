package io.github.lakshdarji.approvals.dashboard;

import java.math.BigDecimal;

public record Dashboard(long pending, long approved, long rejected, long cancelled,
                        BigDecimal approvedExpenses, Double averageHoursToDecide) {}
