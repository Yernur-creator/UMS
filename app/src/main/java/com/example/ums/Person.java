package com.example.ums;

/** Common immutable identity shared by students and teachers. */
public abstract class Person implements NamedRecord {
    private final String firstName;
    private final String lastName;
    protected Person(String firstName, String lastName) {
        this.firstName = firstName;
        this.lastName = lastName;
    }
    @Override public final String getFirstName() { return firstName; }
    @Override public final String getLastName() { return lastName; }
    public abstract String getCategory();
}
