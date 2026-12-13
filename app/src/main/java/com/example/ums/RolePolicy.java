package com.example.ums;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public final class RolePolicy implements AccessPolicy {
    public enum Role { ADMIN, TEACHER, STUDENT }
    public enum Action { VIEW, GRADE, MANAGE }
    private static final Map<Role, Set<Action>> PERMISSIONS;
    static {
        Map<Role, Set<Action>> rules = new EnumMap<>(Role.class);
        rules.put(Role.ADMIN, Collections.unmodifiableSet(EnumSet.allOf(Action.class)));
        rules.put(Role.TEACHER, Collections.unmodifiableSet(EnumSet.of(Action.VIEW, Action.GRADE)));
        rules.put(Role.STUDENT, Collections.unmodifiableSet(EnumSet.of(Action.VIEW)));
        PERMISSIONS = Collections.unmodifiableMap(rules);
    }
    private final Role role;
    public RolePolicy(Role role) { this.role = role; }
    @Override public boolean allows(Action action) {
        Set<Action> allowed = PERMISSIONS.get(role);
        return allowed != null && allowed.contains(action);
    }
}
