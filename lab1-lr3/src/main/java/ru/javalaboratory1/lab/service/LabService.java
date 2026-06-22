package ru.javalaboratory1.lab.service;

import ru.javalaboratory1.lab.storage.FileStorage;
import ru.javalaboratory1.lab.storage.LabData;

import java.nio.file.Path;

/**
 * Связывает три сервиса предметной области с файловым слоем.
 * <p>
 * В ЛР3 источник истины — PostgreSQL, поэтому загрузка из XML здесь
 * убрана: восстановить состояние из XML-снимка без рассинхрона с БД
 * на уровне студенческого кода нельзя. Метод {@link #saveToFile(Path)}
 * остался — это полезный экспорт текущего состояния памяти в XML,
 * совместимый с форматом ЛР2.
 */
public class LabService {

    private final ReagentService reagentService;
    private final ReagentBatchService batchService;
    private final StockMoveService moveService;
    private final FileStorage fileStorage;

    public LabService(ReagentService reagentService,
                      ReagentBatchService batchService,
                      StockMoveService moveService) {
        this.reagentService = reagentService;
        this.batchService = batchService;
        this.moveService = moveService;
        this.fileStorage = new FileStorage();
    }

    /** Сохраняет все данные из памяти в XML-файл (экспорт-снимок). */
    public void saveToFile(Path path) {
        LabData data = new LabData();
        data.setReagents(reagentService.listAll());
        data.setBatches(batchService.listAll());
        data.setMoves(moveService.listAll());
        fileStorage.save(data, path);
    }
}
