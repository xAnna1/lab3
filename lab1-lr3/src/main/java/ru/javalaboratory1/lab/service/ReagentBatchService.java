package ru.javalaboratory1.lab.service;

import ru.javalaboratory1.lab.domain.BatchStatus;
import ru.javalaboratory1.lab.domain.BatchUnit;
import ru.javalaboratory1.lab.domain.ReagentBatch;
import ru.javalaboratory1.lab.domain.StockMoveType;
import ru.javalaboratory1.lab.domain.User;
import ru.javalaboratory1.lab.repository.ReagentBatchRepository;
import ru.javalaboratory1.lab.validation.DateParser;
import ru.javalaboratory1.lab.validation.ReagentBatchValidator;
import ru.javalaboratory1.lab.validation.ValidationUtils;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Партии. Каждая мутация одновременно правит БД и кеш в памяти.
 */
public class ReagentBatchService {

    private final ArrayList<ReagentBatch> batches = new ArrayList<>();
    private final ReagentService reagentService;
    private final UserService userService;
    private final ReagentBatchRepository repository;

    public ReagentBatchService(ReagentService reagentService, UserService userService,
                               ReagentBatchRepository repository) {
        this.reagentService = reagentService;
        this.userService = userService;
        this.repository = repository;
    }

    public long add(ReagentBatch batch) {
        User current = userService.requireAuthenticated();
        reagentService.getById(batch.getReagentId());
        ReagentBatchValidator.validate(batch);
        Instant now = Instant.now();
        batch.setOwnerUsername(current.getLogin());
        batch.setCreatedAt(now);
        batch.setUpdatedAt(now);
        if (batch.getStatus() == null) {
            batch.setStatus(BatchStatus.ACTIVE);
        }
        repository.insert(batch);   // ставит id, выданный БД
        batches.add(batch);
        return batch.getId();
    }

    public ReagentBatch getById(long id) {
        for (ReagentBatch b : batches) {
            if (b.getId() == id) {
                return b;
            }
        }
        throw new IllegalArgumentException("Партия с id=" + id + " не найдена");
    }

    public List<ReagentBatch> listByReagent(long reagentId, boolean activeOnly) {
        List<ReagentBatch> result = new ArrayList<>();
        for (ReagentBatch b : batches) {
            if (b.getReagentId() == reagentId) {
                if (!activeOnly || b.getStatus() == BatchStatus.ACTIVE) {
                    result.add(b);
                }
            }
        }
        return result;
    }

    public List<ReagentBatch> listExpiringBefore(Instant before) {
        List<ReagentBatch> result = new ArrayList<>();
        for (ReagentBatch b : batches) {
            if (b.getExpiresAt() != null && b.getExpiresAt().isBefore(before)) {
                result.add(b);
            }
        }
        return result;
    }

    public void updateField(long id, String field, String value) {
        ReagentBatch batch = getById(id);
        userService.requireOwner(batch.getOwnerUsername());
        switch (field) {
            case "location" -> {
                ValidationUtils.requireNonEmpty(value, "location", 64);
                batch.setLocation(value);
            }
            case "label" -> {
                ValidationUtils.requireNonEmpty(value, "label", 64);
                batch.setLabel(value);
            }
            case "expiresAt" -> {
                if (value.equalsIgnoreCase("null") || value.isEmpty()) {
                    batch.setExpiresAt(null);
                } else {
                    batch.setExpiresAt(DateParser.parseDate(value));
                }
            }
            case "status" -> {
                try {
                    BatchStatus status = BatchStatus.valueOf(value.toUpperCase());
                    batch.setStatus(status);
                } catch (IllegalArgumentException e) {
                    throw new IllegalArgumentException(
                            "Недопустимое значение status: " + value + ". Допустимые: ACTIVE, ARCHIVED");
                }
            }
            default -> throw new IllegalArgumentException(
                    "Неизвестное поле: '" + field + "'. Допустимые: location, label, expiresAt, status");
        }
        batch.setUpdatedAt(Instant.now());
        repository.update(batch);
    }

    public void archive(long id) {
        ReagentBatch batch = getById(id);
        userService.requireOwner(batch.getOwnerUsername());
        if (batch.getStatus() == BatchStatus.ARCHIVED) {
            throw new IllegalArgumentException("Партия #" + id + " уже архивирована");
        }
        batch.setStatus(BatchStatus.ARCHIVED);
        batch.setUpdatedAt(Instant.now());
        repository.update(batch);
    }

    public void remove(long id) {
        ReagentBatch batch = getById(id);
        userService.requireOwner(batch.getOwnerUsername());
        repository.deleteById(id);   // может бросить нарушение FK (есть движения)
        batches.remove(batch);
    }

    /**
     * Применяет движение к партии (изменяет {@code quantityCurrent}).
     * Это внутренняя операция: права на партию проверяет
     * {@link StockMoveService#add}. Здесь сразу пишем изменение в БД,
     * чтобы кеш и таблица не разъехались.
     */
    public void applyMove(long batchId, StockMoveType type, double quantity) {
        ReagentBatch batch = getById(batchId);
        if (batch.getStatus() == BatchStatus.ARCHIVED) {
            throw new IllegalArgumentException(
                    "Нельзя выполнять движения по архивной партии #" + batchId);
        }
        if (type == StockMoveType.OUT && quantity > batch.getQuantityCurrent()) {
            throw new IllegalArgumentException(
                    "Недостаточно остатка: запрошено " + quantity
                            + ", доступно " + batch.getQuantityCurrent());
        }
        if (type == StockMoveType.IN) {
            batch.setQuantityCurrent(batch.getQuantityCurrent() + quantity);
        } else {
            batch.setQuantityCurrent(batch.getQuantityCurrent() - quantity);
        }
        batch.setUpdatedAt(Instant.now());
        repository.update(batch);
    }

    public BatchUnit getUnitForBatch(long batchId) {
        return getById(batchId).getUnit();
    }

    public List<ReagentBatch> listAll() {
        return new ArrayList<>(batches);
    }

    /** Перечитать партии из БД, заменив кеш. */
    public void reload() {
        batches.clear();
        batches.addAll(repository.findAll());
    }
}
