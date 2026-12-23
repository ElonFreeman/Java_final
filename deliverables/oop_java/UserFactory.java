package edu.cjsy.labres.domain;

/** 根据角色枚举创建对应的用户子类实例。 */
public final class UserFactory {

    private UserFactory() {
    }

    public static User restore(Long id, String username, String passwordHash, String realName,
                               String department, Role role, int creditScore) {
        return switch (role) {
            case STUDENT -> new Student(id, username, passwordHash, realName, department, creditScore);
            case TEACHER -> new Teacher(id, username, passwordHash, realName, department, creditScore);
            case ADMIN -> new Admin(id, username, passwordHash, realName, department, creditScore);
        };
    }
}
