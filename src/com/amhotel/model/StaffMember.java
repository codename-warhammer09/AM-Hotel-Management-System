package com.amhotel.model;

/** An individual staff identity; payroll is summarized by department. */
public final class StaffMember extends Person {
    private static final long serialVersionUID = 1L;

    private final Department department;

    public StaffMember(String fullName, String employeeId, Department department) {
        super(fullName, employeeId);
        if (department == null) {
            throw new IllegalArgumentException("A staff department is required.");
        }
        this.department = department;
    }

    public Department getDepartment() {
        return department;
    }
}
