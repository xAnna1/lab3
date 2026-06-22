package ru.javalaboratory1.lab.repository;

import ru.javalaboratory1.lab.domain.User;
import ru.javalaboratory1.lab.service.UserStore;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

/**
 * Репозиторий пользователей. Реализует {@link UserStore}, поэтому
 * {@link ru.javalaboratory1.lab.service.UserService} использует его
 * точно так же, как в этапе 5 использовал файловую реализацию.
 */
public class UserRepository implements UserStore {

    private static final String COLUMNS = "id, login, password_hash, created_at";

    private final Database db;

    public UserRepository(Database db) {
        this.db = db;
    }

    @Override
    public List<User> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM users ORDER BY id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<User> result = new ArrayList<>();
            while (rs.next()) {
                result.add(fromRow(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("не удалось прочитать пользователей: " + e.getMessage());
        }
    }

    @Override
    public void insert(User user) {
        String sql = "INSERT INTO users (login, password_hash, created_at) "
                + "VALUES (?, ?, ?) RETURNING id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, user.getLogin());
            ps.setString(2, user.getPasswordHash());
            JdbcSupport.writeInstant(ps, 3, user.getCreatedAt());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new DatabaseException("не удалось получить id нового пользователя");
                }
                user.setId(rs.getLong("id"));
            }
        } catch (SQLException e) {
            if (JdbcSupport.isUniqueViolation(e)) {
                // Сообщение совпадает с сообщением UserService — единообразно.
                throw new IllegalArgumentException("логин уже занят");
            }
            throw new DatabaseException("не удалось сохранить пользователя: " + e.getMessage());
        }
    }

    private static User fromRow(ResultSet rs) throws SQLException {
        User u = new User();
        u.setId(rs.getLong("id"));
        u.setLogin(rs.getString("login"));
        u.setPasswordHash(rs.getString("password_hash"));
        u.setCreatedAt(JdbcSupport.readInstant(rs, "created_at"));
        return u;
    }
}
