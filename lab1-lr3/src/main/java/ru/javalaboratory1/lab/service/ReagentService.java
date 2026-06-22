package ru.javalaboratory1.lab.service;

import ru.javalaboratory1.lab.domain.Reagent;
import ru.javalaboratory1.lab.domain.User;
import ru.javalaboratory1.lab.repository.ReagentRepository;
import ru.javalaboratory1.lab.validation.ReagentValidator;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

/**
 * Реактивы. Источник истины — PostgreSQL: при старте список подгружается
 * через {@link #reload()} в кеш (ArrayList), и все мутации
 * (add/update/remove) идут одновременно в БД и в кеш.
 */
public class ReagentService {

    private final ArrayList<Reagent> reagents = new ArrayList<>();
    private final UserService userService;
    private final ReagentRepository repository;

    public ReagentService(UserService userService, ReagentRepository repository) {
        this.userService = userService;
        this.repository = repository;
    }

    public long add(Reagent reagent) {
        User current = userService.requireAuthenticated();
        ReagentValidator.validate(reagent);
        Instant now = Instant.now();
        reagent.setOwnerUsername(current.getLogin());
        reagent.setCreatedAt(now);
        reagent.setUpdatedAt(now);
        repository.insert(reagent);   // ставит id, выданный БД
        reagents.add(reagent);
        return reagent.getId();
    }

    public Reagent getById(long id) {
        for (Reagent r : reagents) {
            if (r.getId() == id) {
                return r;
            }
        }
        throw new IllegalArgumentException("Реактив с id=" + id + " не найден");
    }

    public List<Reagent> list(String query) {
        if (query == null || query.isEmpty()) {
            return new ArrayList<>(reagents);
        }
        String lowerQuery = query.toLowerCase();
        List<Reagent> result = new ArrayList<>();
        for (Reagent r : reagents) {
            boolean matchName = r.getName().toLowerCase().contains(lowerQuery);
            boolean matchFormula = r.getFormula() != null
                    && r.getFormula().toLowerCase().contains(lowerQuery);
            boolean matchCas = r.getCas() != null
                    && r.getCas().toLowerCase().contains(lowerQuery);
            if (matchName || matchFormula || matchCas) {
                result.add(r);
            }
        }
        return result;
    }

    public void update(long id, String name, String formula, String cas, String hazardClass) {
        Reagent existing = getById(id);
        userService.requireOwner(existing.getOwnerUsername());
        Reagent candidate = new Reagent();
        candidate.setName(name);
        candidate.setFormula(formula);
        candidate.setCas(cas);
        candidate.setHazardClass(hazardClass);
        ReagentValidator.validate(candidate);
        existing.setName(name);
        existing.setFormula(formula);
        existing.setCas(cas);
        existing.setHazardClass(hazardClass);
        existing.setUpdatedAt(Instant.now());
        repository.update(existing);
    }

    public void remove(long id) {
        Reagent reagent = getById(id);
        userService.requireOwner(reagent.getOwnerUsername());
        repository.deleteById(id);   // может бросить нарушение FK
        reagents.remove(reagent);
    }

    public List<Reagent> listAll() {
        return new ArrayList<>(reagents);
    }

    /** Перечитать список реактивов из БД, заменив кеш. */
    public void reload() {
        reagents.clear();
        reagents.addAll(repository.findAll());
    }
}
