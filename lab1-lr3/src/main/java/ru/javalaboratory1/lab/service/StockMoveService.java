package ru.javalaboratory1.lab.service;

import ru.javalaboratory1.lab.domain.ReagentBatch;
import ru.javalaboratory1.lab.domain.StockMove;
import ru.javalaboratory1.lab.domain.User;
import ru.javalaboratory1.lab.repository.StockMoveRepository;
import ru.javalaboratory1.lab.validation.StockMoveValidator;
import ru.javalaboratory1.lab.validation.ValidationUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Движения. Каждая мутация одновременно правит БД и кеш в памяти.
 */
public class StockMoveService {

    private final ArrayList<StockMove> moves = new ArrayList<>();
    private final ReagentBatchService batchService;
    private final UserService userService;
    private final StockMoveRepository repository;

    public StockMoveService(ReagentBatchService batchService, UserService userService,
                            StockMoveRepository repository) {
        this.batchService = batchService;
        this.userService = userService;
        this.repository = repository;
    }

    public long add(StockMove move) {
        User current = userService.requireAuthenticated();
        StockMoveValidator.validate(move);
        // Движение по чужой партии запрещено — единое правило прав.
        ReagentBatch batch = batchService.getById(move.getBatchId());
        userService.requireOwner(batch.getOwnerUsername());
        move.setUnit(batch.getUnit());
        // applyMove сразу обновит партию и в БД, и в кеше.
        batchService.applyMove(move.getBatchId(), move.getType(), move.getQuantity());
        Instant now = Instant.now();
        move.setOwnerUsername(current.getLogin());
        if (move.getMovedAt() == null) {
            move.setMovedAt(now);
        }
        move.setCreatedAt(now);
        repository.insert(move);     // ставит id, выданный БД
        moves.add(move);
        return move.getId();
    }

    public StockMove getById(long id) {
        for (StockMove m : moves) {
            if (m.getId() == id) {
                return m;
            }
        }
        throw new IllegalArgumentException("Движение с id=" + id + " не найдено");
    }

    public List<StockMove> listByBatch(long batchId, int lastN) {
        batchService.getById(batchId);
        List<StockMove> result = new ArrayList<>();
        for (StockMove m : moves) {
            if (m.getBatchId() == batchId) {
                result.add(m);
            }
        }
        if (lastN > 0 && result.size() > lastN) {
            return new ArrayList<>(result.subList(result.size() - lastN, result.size()));
        }
        return result;
    }

    public void update(long id, String reason) {
        StockMove move = getById(id);
        userService.requireOwner(move.getOwnerUsername());
        ValidationUtils.requireMaxLength(reason, "reason", 128);
        move.setReason(reason);
        repository.update(move);
    }

    public void remove(long id) {
        StockMove move = getById(id);
        userService.requireOwner(move.getOwnerUsername());
        repository.deleteById(id);
        moves.remove(move);
    }

    public List<StockMove> listAll() {
        return new ArrayList<>(moves);
    }

    /** Перечитать движения из БД, заменив кеш. */
    public void reload() {
        moves.clear();
        moves.addAll(repository.findAll());
    }
}
