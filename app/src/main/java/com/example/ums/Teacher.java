package com.example.ums;

public final class Teacher extends Person {
    public final long id;
    private final String email, department;

    public Teacher(long id, String firstName, String lastName, String email, String department) {
        super(firstName, lastName);
        this.id = id;
        this.email = email;
        this.department = department;
    }
    public String getEmail() { return email; }
    public String getDepartment() { return department; }
    @Override public String getCategory() { return "teacher"; }
}
