package ru.javalaboratory1.lab.repository;

import ru.javalaboratory1.lab.domain.BatchStatus;
import ru.javalaboratory1.lab.domain.BatchUnit;
import ru.javalaboratory1.lab.domain.ReagentBatch;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class ReagentBatchRepository {

    private static final String COLUMNS =
            "id, reagent_id, label, quantity_current, unit, location, expires_at, "
                    + "status, owner_username, created_at, updated_at";

    private final Database db;

    public ReagentBatchRepository(Database db) {
        this.db = db;
    }

    public List<ReagentBatch> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM reagent_batches ORDER BY id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<ReagentBatch> result = new ArrayList<>();
            while (rs.next()) {
                result.add(fromRow(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("не удалось прочитать партии: " + e.getMessage());
        }
    }

    public ReagentBatch findById(long id) {
        String sql = "SELECT " + COLUMNS + " FROM reagent_batches WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? fromRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось прочитать партию #" + id + ": " + e.getMessage());
        }
    }

    public void insert(ReagentBatch b) {
        String sql = "INSERT INTO reagent_batches "
                + "(reagent_id, label, quantity_current, unit, location, expires_at, "
                + "status, owner_username, created_at, updated_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, b.getReagentId());
            ps.setString(2, b.getLabel());
            ps.setDouble(3, b.getQuantityCurrent());
            ps.setString(4, b.getUnit().name());
            ps.setString(5, b.getLocation());
            JdbcSupport.writeInstant(ps, 6, b.getExpiresAt());
            ps.setString(7, b.getStatus().name());
            ps.setString(8, b.getOwnerUsername());
            JdbcSupport.writeInstant(ps, 9, b.getCreatedAt());
            JdbcSupport.writeInstant(ps, 10, b.getUpdatedAt());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new DatabaseException("не удалось получить id новой партии");
                }
                b.setId(rs.getLong("id"));
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось сохранить партию: " + e.getMessage());
        }
    }

    public void update(ReagentBatch b) {
        String sql = "UPDATE reagent_batches "
                + "SET label = ?, quantity_current = ?, unit = ?, location = ?, "
                + "expires_at = ?, status = ?, updated_at = ? "
                + "WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, b.getLabel());
            ps.setDouble(2, b.getQuantityCurrent());
            ps.setString(3, b.getUnit().name());
            ps.setString(4, b.getLocation());
            JdbcSupport.writeInstant(ps, 5, b.getExpiresAt());
            ps.setString(6, b.getStatus().name());
            JdbcSupport.writeInstant(ps, 7, b.getUpdatedAt());
            ps.setLong(8, b.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось обновить партию #" + b.getId() + ": " + e.getMessage());
        }
    }

    public void deleteById(long id) {
        String sql = "DELETE FROM reagent_batches WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            if (JdbcSupport.isForeignKeyViolation(e)) {
                throw new IllegalArgumentException(
                        "нельзя удалить партию #" + id
                                + ": на неё ссылаются движения. Удалите их сначала.");
            }
            throw new DatabaseException(
                    "не удалось удалить партию #" + id + ": " + e.getMessage());
        }
    }

    public List<ReagentBatch> findByReagentId(long reagentId) {
        String sql = "SELECT " + COLUMNS + " FROM reagent_batches WHERE reagent_id = ? ORDER BY id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, reagentId);
            try (ResultSet rs = ps.executeQuery()) {
                List<ReagentBatch> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(fromRow(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось прочитать партии реактива #" + reagentId + ": " + e.getMessage());
        }
    }

    private static ReagentBatch fromRow(ResultSet rs) throws SQLException {
        ReagentBatch b = new ReagentBatch();
        b.setId(rs.getLong("id"));
        b.setReagentId(rs.getLong("reagent_id"));
        b.setLabel(rs.getString("label"));
        b.setQuantityCurrent(rs.getDouble("quantity_current"));
        b.setUnit(BatchUnit.valueOf(rs.getString("unit")));
        b.setLocation(rs.getString("location"));
        b.setExpiresAt(JdbcSupport.readInstant(rs, "expires_at"));
        b.setStatus(BatchStatus.valueOf(rs.getString("status")));
        b.setOwnerUsername(rs.getString("owner_username"));
        b.setCreatedAt(JdbcSupport.readInstant(rs, "created_at"));
        b.setUpdatedAt(JdbcSupport.readInstant(rs, "updated_at"));
        return b;
    }
}
