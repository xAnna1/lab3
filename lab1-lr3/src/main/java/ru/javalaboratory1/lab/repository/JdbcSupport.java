package ru.javalaboratory1.lab.repository;

import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;

/**
 * Утилиты для повторно используемого кода JDBC:
 * проверка кодов ошибок PostgreSQL и (де)сериализация {@link Instant}
 * в столбец {@code TIMESTAMPTZ}.
 */
public final class JdbcSupport {

    /** Код ошибки нарушения уникальности (например, повторный логин). */
    public static final String UNIQUE_VIOLATION = "23505";

    /** Код ошибки нарушения внешнего ключа (попытка удалить нечто, на что ссылаются). */
    public static final String FK_VIOLATION = "23503";

    private JdbcSupport() {}

    public static boolean isUniqueViolation(SQLException e) {
        return UNIQUE_VIOLATION.equals(e.getSQLState());
    }

    public static boolean isForeignKeyViolation(SQLException e) {
        return FK_VIOLATION.equals(e.getSQLState());
    }

    /** Прочитать {@code TIMESTAMPTZ} как {@link Instant}, либо {@code null}. */
    public static Instant readInstant(ResultSet rs, String column) throws SQLException {
        OffsetDateTime odt = rs.getObject(column, OffsetDateTime.class);
        return odt == null ? null : odt.toInstant();
    }

    /** Записать {@link Instant} в {@code TIMESTAMPTZ}; {@code null} — как SQL NULL. */
    public static void writeInstant(PreparedStatement ps, int index, Instant value) throws SQLException {
        if (value == null) {
            ps.setNull(index, Types.TIMESTAMP_WITH_TIMEZONE);
        } else {
            ps.setObject(index, OffsetDateTime.ofInstant(value, ZoneOffset.UTC));
        }
    }
}
