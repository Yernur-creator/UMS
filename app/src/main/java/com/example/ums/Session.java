package com.example.ums;

public final class Session {
    private static RolePolicy.Role role;
    private static long studentId;
    private static long teacherId;
    private Session() { }
    public static void login(RolePolicy.Role value) { if (value == RolePolicy.Role.STUDENT) throw new IllegalArgumentException("Student identity required"); role = value; studentId = 0; }
    public static void loginStudent(long id) { if(id<=0) throw new IllegalArgumentException("Student identity required"); studentId=id; role=RolePolicy.Role.STUDENT; }
    public static void loginTeacher(long id) { if(id<=0) throw new IllegalArgumentException("Teacher identity required"); teacherId=id;studentId=0;role=RolePolicy.Role.TEACHER; }
    public static long teacherId() { return role==RolePolicy.Role.TEACHER?teacherId:0; }
    public static void logout() { role = null; studentId = 0; teacherId=0; }
    public static boolean isLoggedIn() { return role != null; }
    public static boolean canManage() { return role != null && new RolePolicy(role).allows(RolePolicy.Action.MANAGE); }
    public static long studentId() { return role == RolePolicy.Role.STUDENT ? studentId : 0; }
    public static boolean canAccessStudent(long id) { return role == RolePolicy.Role.STUDENT && studentId > 0 && studentId == id; }
    public static RolePolicy.Role role() { return role; }
}
