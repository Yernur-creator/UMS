package com.example.ums;

public final class Session {
    private static RolePolicy.Role role;
    private Session() { }
    public static void login(RolePolicy.Role value) { role = value; }
    public static void logout() { role = null; }
    public static boolean isLoggedIn() { return role != null; }
    public static boolean canManage() { return role != null && new RolePolicy(role).allows(RolePolicy.Action.MANAGE); }
    public static RolePolicy.Role role() { return role; }
}
