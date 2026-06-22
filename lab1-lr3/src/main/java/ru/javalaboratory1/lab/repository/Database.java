package ru.javalaboratory1.lab.repository;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Доступ к подключению PostgreSQL.
 * <p>
 * Настройки читаются из файла {@code config.properties} (см.
 * {@code config.properties.example}). Переменные окружения
 * {@code DB_URL}, {@code DB_USER}, {@code DB_PASSWORD} имеют приоритет
 * над файлом — это удобно в CI/CD и для локального тестирования.
 * <p>
 * Каждый запрос репозитория открывает собственное соединение через
 * {@link #openConnection()} и закрывает его в {@code try-with-resources} —
 * никаких глобальных «висящих» соединений.
 */
public class Database {

    private final String url;
    private final String user;
    private final String password;

    public Database(Path configPath) {
        Properties props = new Properties();
        if (configPath != null && Files.exists(configPath)) {
            try (InputStream in = Files.newInputStream(configPath)) {
                props.load(in);
            } catch (IOException e) {
                throw new DatabaseException(
                        "не удалось прочитать " + configPath + ": " + e.getMessage());
            }
        }
        this.url = pick("DB_URL", props.getProperty("db.url"));
        this.user = pick("DB_USER", props.getProperty("db.user"));
        this.password = pick("DB_PASSWORD", props.getProperty("db.password"));

        if (url == null || url.isBlank()) {
            throw new DatabaseException(
                    "не задан адрес БД (db.url). Создайте config.properties по образцу "
                            + "config.properties.example или укажите переменную окружения DB_URL.");
        }
    }

    /** Открывает новое соединение. Закрывать обязан вызывающий. */
    public Connection openConnection() throws SQLException {
        return DriverManager.getConnection(url, user, password);
    }

    /**
     * Проверка соединения при старте программы. Если БД недоступна —
     * бросает {@link DatabaseException} с понятным сообщением.
     */
    public void verifyConnection() {
        try (Connection ignored = openConnection()) {
            // Соединение открылось и закрылось — БД доступна.
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось подключиться к базе данных. Проверьте настройки подключения.");
        }
    }

    private static String pick(String envKey, String fallback) {
        String fromEnv = System.getenv(envKey);
        if (fromEnv != null && !fromEnv.isBlank()) {
            return fromEnv;
        }
        return fallback;
    }
}
