package ru.javalaboratory1.lab.validation;

public class UserValidator {

    private UserValidator() {}

    public static void validateLogin(String login) {
        if (login == null || login.trim().isEmpty()) {
            throw new IllegalArgumentException("логин не может быть пустым");
        }
        if (login.length() > 64) {
            throw new IllegalArgumentException("логин не может превышать 64 символов");
        }
    }

    public static void validatePassword(String password) {
        if (password == null || password.isEmpty()) {
            throw new IllegalArgumentException("пароль не может быть пустым");
        }
    }
}
