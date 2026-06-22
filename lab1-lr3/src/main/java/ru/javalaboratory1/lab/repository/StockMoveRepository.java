package ru.javalaboratory1.lab.repository;

import ru.javalaboratory1.lab.domain.BatchUnit;
import ru.javalaboratory1.lab.domain.StockMove;
import ru.javalaboratory1.lab.domain.StockMoveType;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.List;

public class StockMoveRepository {

    private static final String COLUMNS =
            "id, batch_id, type, quantity, unit, reason, owner_username, moved_at, created_at";

    private final Database db;

    public StockMoveRepository(Database db) {
        this.db = db;
    }

    public List<StockMove> findAll() {
        String sql = "SELECT " + COLUMNS + " FROM stock_moves ORDER BY id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            List<StockMove> result = new ArrayList<>();
            while (rs.next()) {
                result.add(fromRow(rs));
            }
            return result;
        } catch (SQLException e) {
            throw new DatabaseException("не удалось прочитать движения: " + e.getMessage());
        }
    }

    public StockMove findById(long id) {
        String sql = "SELECT " + COLUMNS + " FROM stock_moves WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? fromRow(rs) : null;
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось прочитать движение #" + id + ": " + e.getMessage());
        }
    }

    public void insert(StockMove m) {
        String sql = "INSERT INTO stock_moves "
                + "(batch_id, type, quantity, unit, reason, owner_username, moved_at, created_at) "
                + "VALUES (?, ?, ?, ?, ?, ?, ?, ?) RETURNING id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, m.getBatchId());
            ps.setString(2, m.getType().name());
            ps.setDouble(3, m.getQuantity());
            ps.setString(4, m.getUnit().name());
            ps.setString(5, m.getReason());
            ps.setString(6, m.getOwnerUsername());
            JdbcSupport.writeInstant(ps, 7, m.getMovedAt());
            JdbcSupport.writeInstant(ps, 8, m.getCreatedAt());
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) {
                    throw new DatabaseException("не удалось получить id нового движения");
                }
                m.setId(rs.getLong("id"));
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось сохранить движение: " + e.getMessage());
        }
    }

    public void update(StockMove m) {
        String sql = "UPDATE stock_moves SET reason = ? WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, m.getReason());
            ps.setLong(2, m.getId());
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось обновить движение #" + m.getId() + ": " + e.getMessage());
        }
    }

    public void deleteById(long id) {
        String sql = "DELETE FROM stock_moves WHERE id = ?";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, id);
            ps.executeUpdate();
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось удалить движение #" + id + ": " + e.getMessage());
        }
    }

    public List<StockMove> findByBatchId(long batchId) {
        String sql = "SELECT " + COLUMNS + " FROM stock_moves WHERE batch_id = ? ORDER BY id";
        try (Connection c = db.openConnection();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setLong(1, batchId);
            try (ResultSet rs = ps.executeQuery()) {
                List<StockMove> result = new ArrayList<>();
                while (rs.next()) {
                    result.add(fromRow(rs));
                }
                return result;
            }
        } catch (SQLException e) {
            throw new DatabaseException(
                    "не удалось прочитать движения партии #" + batchId + ": " + e.getMessage());
        }
    }

    private static StockMove fromRow(ResultSet rs) throws SQLException {
        StockMove m = new StockMove();
        m.setId(rs.getLong("id"));
        m.setBatchId(rs.getLong("batch_id"));
        m.setType(StockMoveType.valueOf(rs.getString("type")));
        m.setQuantity(rs.getDouble("quantity"));
        m.setUnit(BatchUnit.valueOf(rs.getString("unit")));
        m.setReason(rs.getString("reason"));
        m.setOwnerUsername(rs.getString("owner_username"));
        m.setMovedAt(JdbcSupport.readInstant(rs, "moved_at"));
        m.setCreatedAt(JdbcSupport.readInstant(rs, "created_at"));
        return m;
    }
}
