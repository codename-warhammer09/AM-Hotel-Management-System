package com.amhotel.model;

import java.io.Serializable;

public final class StaffDepartment implements Serializable {
    private static final long serialVersionUID = 1L;

    private final Department department;
    private int headcount;
    private double monthlySalary;

    public StaffDepartment(Department department, int headcount, double monthlySalary) {
        this.department = department;
        setHeadcount(headcount);
        setMonthlySalary(monthlySalary);
    }

    public Department getDepartment() {
        return department;
    }

    public int getHeadcount() {
        return headcount;
    }

    public void setHeadcount(int headcount) {
        if (headcount < 0) {
            throw new IllegalArgumentException("Headcount cannot be negative.");
        }
        this.headcount = headcount;
    }

    public double getMonthlySalary() {
        return monthlySalary;
    }

    public void setMonthlySalary(double monthlySalary) {
        if (!Double.isFinite(monthlySalary) || monthlySalary < 0) {
            throw new IllegalArgumentException("Salary cannot be negative.");
        }
        this.monthlySalary = monthlySalary;
    }

    public double getMonthlyPayroll() {
        return headcount * monthlySalary;
    }
}
