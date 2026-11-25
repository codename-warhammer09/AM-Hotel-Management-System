package com.amhotel.model;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

/**
 * A point-in-time P&amp;L calculation built from the hotel's current ledger and overheads.
 */
public final class FinancialSummary {
    private final double grossRevenue;
    private final Map<Department, Double> payrollByDepartment;
    private final double payroll;
    private final double fixedExpenses;
    private final double utilityExpenses;
    private final double totalExpenses;
    private final double netIncome;

    public FinancialSummary(double grossRevenue, Map<Department, Double> payrollByDepartment,
                            double fixedExpenses, double utilityExpenses) {
        this.grossRevenue = grossRevenue;
        this.payrollByDepartment = Collections.unmodifiableMap(new EnumMap<>(payrollByDepartment));
        this.payroll = payrollByDepartment.values().stream().mapToDouble(Double::doubleValue).sum();
        this.fixedExpenses = fixedExpenses;
        this.utilityExpenses = utilityExpenses;
        this.totalExpenses = payroll + fixedExpenses + utilityExpenses;
        this.netIncome = grossRevenue - totalExpenses;
    }

    public double getGrossRevenue() {
        return grossRevenue;
    }

    public Map<Department, Double> getPayrollByDepartment() {
        return payrollByDepartment;
    }

    public double getPayroll() {
        return payroll;
    }

    public double getFixedExpenses() {
        return fixedExpenses;
    }

    public double getUtilityExpenses() {
        return utilityExpenses;
    }

    public double getTotalExpenses() {
        return totalExpenses;
    }

    public double getNetIncome() {
        return netIncome;
    }
}
