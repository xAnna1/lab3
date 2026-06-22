package ru.javalaboratory1.lab.repository;

import ru.javalaboratory1.lab.domain.Reagent;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ReagentRepository {

    private static final String COLUMNS =
            "id, name, formula, cas, hazard_class, owner_username, created_at, updated_at";

    private final Database db;

    public ReagentRepository(Database db) {
        this.db = db;
    }

    public List<Reagent> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM reagents ORDER BY id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<Reagent> result = new ArrayList<>();
            while (rs.next()) {
                result.add(fromRow(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("не удалось прочитать реактивы: " + e.getMessage());
        }
    }

    public Reagent findById(long id) {
        String sql = "SELECT " + COLUMNS + " FROM reagents WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? fromRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось прочитать реактив #" + id + ": " + e.getMessage());
        }
    }

    public void insert(Reagent r) {
        String sql = "INSERT INTO reagents "
                + "(name, formula, cas, hazard_class, owner_username, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?) RETURNING id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, r.getName());
            ps.setString(2, r.getFormula());
            ps.setString(3, r.getCas());
            ps.setString(4, r.getHazardClass());
            ps.setString(5, r.getOwnerUsername());
            JdbcSupport.writeInstant(ps, 6, r.getCreatedAt());
            JdbcSupport.writeInstant(ps, 7, r.getUpdatedAt());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new DatabaseException("не удалось получить id нового реактива");
                }
                r.setId(rs.getLong("id"));
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось сохранить реактив: " + e.getMessage());
        }
    }

    public void update(Reagent r) {
        String sql = "UPDATE reagents "
                + "SET name = ?, formula = ?, cas = ?, hazard_class = ?, updated_at = ? "
                + "WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, r.getName());
            ps.setString(2, r.getFormula());
            ps.setString(3, r.getCas());
            ps.setString(4, r.getHazardClass());
            JdbcSupport.writeInstant(ps, 5, r.getUpdatedAt());
            ps.setLong(6, r.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось обновить реактив #" + r.getId() + ": " + e.getMessage());
        }
    }

    public void deleteById(long id) {
        String sql = "DELETE FROM reagents WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            if (JdbcSupport.isForeignKeyViolation(e)) {
                throw new IllegalArgumentException(
                        "нельзя удалить реактив #" + id
                                + ": на него ссылаются партии. Удалите их сначала.");
            }
            throw new DatabaseException(
                    "не удалось удалить реактив #" + id + ": " + e.getMessage());
        }
    }

    private static Reagent fromRow(ResultSet rs) throws SQLException {
        Reagent r = new Reagent();
        r.setId(rs.getLong("id"));
        r.setName(rs.getString("name"));
        r.setFormula(rs.getString("formula"));
        r.setCas(rs.getString("cas"));
        r.setHazardClass(rs.getString("hazard_class"));
        r.setOwnerUsername(rs.getString("owner_username"));
        r.setCreatedAt(JdbcSupport.readInstant(rs, "created_at"));
        r.setUpdatedAt(JdbcSupport.readInstant(rs, "updated_at"));
        return r;
    }
}
