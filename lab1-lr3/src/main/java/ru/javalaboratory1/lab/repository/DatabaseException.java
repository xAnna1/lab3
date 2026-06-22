package ru.javalaboratory1.lab.repository;

/**
 * Понятная ошибка работы с БД. Сообщение пригодно для показа пользователю
 * (в CLI или через Alert) без stacktrace.
 */
public class DatabaseException extends RuntimeException {

    public DatabaseException(String message) {
        super(message);
    }

    public DatabaseException(String message, Throwable cause) {
        super(message, cause);
    }
}
