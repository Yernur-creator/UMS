package com.example.ums;

public interface AccessPolicy {
    boolean allows(RolePolicy.Action action);
}
