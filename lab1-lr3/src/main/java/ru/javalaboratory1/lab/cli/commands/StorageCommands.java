package ru.javalaboratory1.lab.cli.commands;

import ru.javalaboratory1.lab.cli.ConsoleIO;
import ru.javalaboratory1.lab.service.LabService;

import java.nio.file.Path;
import java.nio.file.Paths;

/**
 * CLI-команда save — экспорт текущего состояния памяти в XML-файл
 * (совместимый с форматом ЛР2). Сама файл не пишет — делегирует в LabService.
 */
public class StorageCommands {

    private final ConsoleIO io;
    private final LabService labService;

    public StorageCommands(ConsoleIO io, LabService labService) {
        this.io = io;
        this.labService = labService;
    }

    public void runSave(String[] parts) {
        if (parts.length < 2) {
            throw new IllegalArgumentException("Укажите путь к файлу: save <path>");
        }
        Path path = Paths.get(parts[1]);
        labService.saveToFile(path);
        io.println("OK данные сохранены в файл: " + path);
    }
}
