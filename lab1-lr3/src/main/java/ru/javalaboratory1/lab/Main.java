package ru.javalaboratory1.lab;

import javafx.application.Application;
import ru.javalaboratory1.lab.cli.CommandRunner;
import ru.javalaboratory1.lab.cli.ConsoleIO;
import ru.javalaboratory1.lab.repository.Database;
import ru.javalaboratory1.lab.repository.DatabaseException;
import ru.javalaboratory1.lab.repository.ReagentBatchRepository;
import ru.javalaboratory1.lab.repository.ReagentRepository;
import ru.javalaboratory1.lab.repository.StockMoveRepository;
import ru.javalaboratory1.lab.repository.UserRepository;
import ru.javalaboratory1.lab.service.LabService;
import ru.javalaboratory1.lab.service.ReagentBatchService;
import ru.javalaboratory1.lab.service.ReagentService;
import ru.javalaboratory1.lab.service.StockMoveService;
import ru.javalaboratory1.lab.service.UserService;
import ru.javalaboratory1.lab.ui.MainApp;

import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Scanner;

/**
 * Точка входа.
 *
 * <ul>
 *   <li>Без аргументов — JavaFX UI с окном входа.</li>
 *   <li>С первым аргументом «cli» — консольный режим.</li>
 * </ul>
 *
 * Хранилище — PostgreSQL. Адрес/логин/пароль БД берутся из
 * {@code config.properties} (или переменных окружения DB_URL/DB_USER/DB_PASSWORD).
 */
public class Main {

    /** Путь к конфигурации БД. */
    public static final Path CONFIG_FILE = Paths.get("config.properties");

    public static void main(String[] args) {
        if (args.length > 0 && "cli".equalsIgnoreCase(args[0])) {
            runCli();
        } else {
            Application.launch(MainApp.class, args);
        }
    }

    private static void runCli() {
        ConsoleIO io = new ConsoleIO(new Scanner(System.in));
        try {
            Database db = new Database(CONFIG_FILE);
            db.verifyConnection();

            UserRepository userRepo = new UserRepository(db);
            ReagentRepository reagentRepo = new ReagentRepository(db);
            ReagentBatchRepository batchRepo = new ReagentBatchRepository(db);
            StockMoveRepository moveRepo = new StockMoveRepository(db);

            UserService userService = new UserService(userRepo);
            ReagentService reagentService = new ReagentService(userService, reagentRepo);
            ReagentBatchService batchService =
                    new ReagentBatchService(reagentService, userService, batchRepo);
            StockMoveService moveService =
                    new StockMoveService(batchService, userService, moveRepo);
            LabService labService = new LabService(reagentService, batchService, moveService);

            reagentService.reload();
            batchService.reload();
            moveService.reload();

            io.println("Подключение к БД установлено. Загружено реактивов: "
                    + reagentService.listAll().size()
                    + ", партий: " + batchService.listAll().size()
                    + ", движений: " + moveService.listAll().size() + ".");

            CommandRunner runner = new CommandRunner(
                    io, userService, reagentService, batchService, moveService, labService);
            runner.run();

        } catch (DatabaseException e) {
            io.println("Ошибка: " + e.getMessage());
        }
    }
}
