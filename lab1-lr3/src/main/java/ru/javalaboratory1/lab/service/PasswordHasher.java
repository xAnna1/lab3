package ru.javalaboratory1.lab.service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * Хеширование паролей через SHA-256.
 * <p>
 * Соль и многократные раунды (PBKDF2 / bcrypt) не используются осознанно:
 * проект учебный, без внешних библиотек. Это упрощение задокументировано
 * в README. В реальной системе хеш с одной итерацией SHA-256 без соли
 * для паролей недопустим.
 */
public class PasswordHasher {

    private PasswordHasher() {}

    /** Возвращает шестнадцатеричное представление SHA-256-хеша пароля (UTF-8). */
    public static String hash(String password) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(password.getBytes(StandardCharsets.UTF_8));
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte b : bytes) {
                hex.append(String.format("%02x", b));
            }
            return hex.toString();
        } catch (NoSuchAlgorithmException e) {
            // SHA-256 обязан быть в каждой JDK — но компилятор требует обработать.
            throw new IllegalStateException("Алгоритм SHA-256 недоступен", e);
        }
    }

    /** Проверяет, что пароль соответствует ранее сохранённому хешу. */
    public static boolean matches(String password, String expectedHash) {
        return hash(password).equals(expectedHash);
    }
}
