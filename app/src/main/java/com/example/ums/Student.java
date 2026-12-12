package com.example.ums;

public final class Student extends Person {
    public final long id;
    private final String email, major;
    public final int course;
    private final String groupName;

    public Student(long id, String firstName, String lastName, String email, String major, int course) {
        this(id, firstName, lastName, email, major, course, null);
    }

    public Student(long id, String firstName, String lastName, String email, String major, int course, String groupName) {
        super(firstName, lastName);
        this.groupName = groupName;
        this.id = id;
        this.email = email;
        this.major = major;
        this.course = course;
    }
    public String getEmail() { return email; }
    public String getMajor() { return major; }
    public String getGroupName() { return groupName; }
    @Override public String getCategory() { return "student"; }
}
